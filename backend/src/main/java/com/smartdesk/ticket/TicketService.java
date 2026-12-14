package com.smartdesk.ticket;

import com.smartdesk.common.exception.BusinessException;
import com.smartdesk.common.response.PageResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.data.domain.*;
import java.sql.Statement;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import jakarta.validation.constraints.*;

@Service
public class TicketService {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    public TicketService(JdbcTemplate db,ObjectMapper json){this.db=db;this.json=json;}
    public record Input(@NotNull @Positive Long departmentId,@NotNull @Positive Long categoryId,@NotNull @Positive Long requestTypeId,@NotBlank @Size(max=255) String title,@NotBlank @Size(max=5000) String description,@NotNull @Pattern(regexp="LOW|MEDIUM|HIGH|CRITICAL") String requestedPriority){}
    public record Edit(@NotNull @PositiveOrZero Long version,@NotNull @jakarta.validation.Valid Input ticket){}
    public record Cancel(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=2000) String reason){}
    public record Creation(Map<String,Object> ticket,boolean replay){}
    private static final String SELECT="SELECT v.id,v.ticket_code AS ticketCode,v.requester_id AS requesterId,v.assignee_id AS assigneeId,v.department_id AS departmentId,v.department_name AS departmentName,v.category_id AS categoryId,v.category_name AS categoryName,v.request_type_id AS requestTypeId,v.request_type_name AS requestTypeName,v.title,v.description,v.priority_code AS priority,rp.code AS requestedPriority,v.status,v.version,v.created_at AS createdAt,v.updated_at AS updatedAt,v.cancelled_at AS cancelledAt FROM v_ticket_overview v JOIN priorities rp ON rp.id=v.requested_priority_id ";
    private long actor(Authentication a){return Long.parseLong(a.getName());}
    private boolean has(Authentication a,String p){return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals(p));}
    private BusinessException error(String c,String m,HttpStatus s){return new BusinessException(c,m,s);}
    private long count(String sql,Object... args){return db.queryForObject(sql,Long.class,args);}
    private Map<String,Object> one(String sql,Object... args){return db.queryForList(sql,args).stream().findFirst().orElseThrow(()->error("TICKET_NOT_FOUND","Không tìm thấy yêu cầu.",HttpStatus.NOT_FOUND));}
    private String scope(Authentication a,List<Object> args,boolean ownOnly,boolean queueOnly){
        List<String> clauses=new ArrayList<>();
        if(!queueOnly && has(a,"TICKET_VIEW_OWN")){clauses.add("v.requester_id=?");args.add(actor(a));}
        if(!ownOnly && has(a,"TICKET_VIEW_DEPARTMENT")){
            clauses.add("EXISTS (SELECT 1 FROM support_group_members m JOIN support_groups g ON g.id=m.group_id JOIN users u ON u.id=m.user_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE m.user_id=? AND g.department_id=v.department_id AND g.active=1 AND u.status='ACTIVE' AND u.department_id=g.department_id AND ((m.member_type='MANAGER' AND r.code='SUPPORT_MANAGER') OR (m.member_type='AGENT' AND r.code='SUPPORT_AGENT' AND v.assignee_id=u.id)))");args.add(actor(a));
        }
        return clauses.isEmpty()?"1=0":"("+String.join(" OR ",clauses)+")";
    }
    @Transactional(readOnly=true)
    public PageResponse<Map<String,Object>> list(Authentication a,boolean own,boolean queue,String keyword,TicketStatus status,Long department,int page,int size){
        if(page<0||size<1||size>100)throw error("INVALID_PAGINATION","Phân trang không hợp lệ.",HttpStatus.BAD_REQUEST);
        List<Object> args=new ArrayList<>();String where=" WHERE "+scope(a,args,own,queue);
        if(keyword!=null&&!keyword.isBlank()){where+=" AND (LOCATE(LOWER(?),LOWER(v.title))>0 OR LOCATE(LOWER(?),LOWER(v.ticket_code))>0)";args.add(keyword.trim());args.add(keyword.trim());}
        if(status!=null){where+=" AND v.status=?";args.add(status.name());}
        if(department!=null){where+=" AND v.department_id=?";args.add(department);}
        long total=count("SELECT COUNT(*) FROM v_ticket_overview v"+where,args.toArray());
        args.add(size);args.add((long)page*size);
        var rows=db.queryForList(SELECT+where+" ORDER BY v.created_at DESC,v.id DESC LIMIT ? OFFSET ?",args.toArray());
        return PageResponse.from(new PageImpl<>(rows,PageRequest.of(page,size),total));
    }
    @Transactional(readOnly=true)
    public Map<String,Object> get(Authentication a,long id){List<Object> args=new ArrayList<>();args.add(id);String s=scope(a,args,false,false);return one(SELECT+" WHERE v.id=? AND "+s,args.toArray());}
    @Transactional(readOnly=true)
    public List<Map<String,Object>> histories(Authentication a,long id){get(a,id);List<Object> args=new ArrayList<>();args.add(id);String s=scope(a,args,false,true);boolean internal=count("SELECT COUNT(*) FROM v_ticket_overview v WHERE v.id=? AND "+s,args.toArray())>0;return db.queryForList("SELECT id,actor_id AS actorId,action,old_status AS oldStatus,new_status AS newStatus,reason,created_at AS createdAt FROM ticket_histories WHERE ticket_id=?"+(internal?"":" AND visibility='PUBLIC'")+" ORDER BY id",id);}
    private long priority(String code){return db.queryForList("SELECT id FROM priorities WHERE code=? AND active=1",Long.class,code).stream().findFirst().orElseThrow(()->error("INVALID_PRIORITY","Mức ưu tiên không hợp lệ.",HttpStatus.BAD_REQUEST));}
    private void validateCatalog(Input i){if(count("SELECT COUNT(*) FROM request_types rt JOIN categories c ON c.id=rt.category_id JOIN departments d ON d.id=c.department_id WHERE rt.id=? AND c.id=? AND d.id=? AND rt.active=1 AND c.active=1 AND d.active=1 AND d.is_support=1",i.requestTypeId(),i.categoryId(),i.departmentId())==0)throw error("INVALID_CATALOG","Danh mục hoặc loại yêu cầu không hợp lệ.",HttpStatus.BAD_REQUEST);}
    private void lockDept(long id){if(db.queryForList("SELECT id FROM departments WHERE id=? FOR UPDATE",Long.class,id).isEmpty())throw error("DEPARTMENT_NOT_FOUND","Không tìm thấy phòng ban.",HttpStatus.NOT_FOUND);}
    private String hash(Input i){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsString(i).getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
    @Transactional
    public Creation create(Authentication a,Input i,String key){
        long user=actor(a); if(key==null||!key.matches("[A-Za-z0-9_-]{1,128}"))throw error("INVALID_IDEMPOTENCY_KEY","Idempotency-Key bắt buộc, tối đa 128 ký tự.",HttpStatus.BAD_REQUEST);
        String h=hash(i);
        // Unique key serializes duplicate requests; reservation and ticket share transaction.
        db.update("INSERT INTO idempotency_keys(user_id,request_key,request_hash,expires_at) VALUES (?,?,?,DATE_ADD(UTC_TIMESTAMP(6),INTERVAL 24 HOUR)) ON DUPLICATE KEY UPDATE id=id",user,key,h);
        var k=db.queryForMap("SELECT id,request_hash,ticket_id FROM idempotency_keys WHERE user_id=? AND request_key=? FOR UPDATE",user,key);
        if(!h.equals(k.get("request_hash")))throw error("IDEMPOTENCY_CONFLICT","Khóa đã được sử dụng với nội dung khác.",HttpStatus.CONFLICT);
        if(k.get("ticket_id")!=null)return new Creation(get(a,((Number)k.get("ticket_id")).longValue()),true);
        lockDept(i.departmentId());validateCatalog(i);long requested=priority(i.requestedPriority());long actual=priority("MEDIUM");
        GeneratedKeyHolder holder=new GeneratedKeyHolder();
        db.update(c->{var p=c.prepareStatement("INSERT INTO tickets(requester_id,request_type_id,requested_priority_id,priority_id,title,description) VALUES (?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);p.setLong(1,user);p.setLong(2,i.requestTypeId());p.setLong(3,requested);p.setLong(4,actual);p.setString(5,i.title().trim());p.setString(6,i.description().trim());return p;},holder);
        long id=Objects.requireNonNull(holder.getKey()).longValue();
        history(id,user,"TICKET_CREATED",null,"NEW",null);
        db.update("UPDATE idempotency_keys SET ticket_id=? WHERE id=?",id,k.get("id"));
        db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT DISTINCT u.id,?,'TICKET_CREATED','Yêu cầu hỗ trợ mới','Có yêu cầu mới cần tiếp nhận.' FROM users u JOIN support_group_members m ON m.user_id=u.id JOIN support_groups g ON g.id=m.group_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE g.department_id=? AND g.active=1 AND m.member_type='MANAGER' AND u.status='ACTIVE' AND u.department_id=g.department_id AND r.code='SUPPORT_MANAGER'",id,i.departmentId());
        return new Creation(get(a,id),false);
    }
    private Map<String,Object> ownedNew(Authentication a,long id,long version){var t=one("SELECT id,requester_id,status,version FROM tickets WHERE id=? AND requester_id=? FOR UPDATE",id,actor(a));if(!"NEW".equals(t.get("status")))throw error("INVALID_TICKET_STATUS","Chỉ thực hiện khi Chờ tiếp nhận.",HttpStatus.CONFLICT);if(((Number)t.get("version")).longValue()!=version)throw error("VERSION_CONFLICT","Dữ liệu đã thay đổi. Vui lòng tải lại.",HttpStatus.CONFLICT);return t;}
    @Transactional public Map<String,Object> edit(Authentication a,long id,Edit e){Input i=e.ticket();lockDept(i.departmentId());ownedNew(a,id,e.version());validateCatalog(i);long requested=priority(i.requestedPriority());db.update("UPDATE tickets SET request_type_id=?,requested_priority_id=?,title=?,description=?,version=version+1 WHERE id=?",i.requestTypeId(),requested,i.title().trim(),i.description().trim(),id);history(id,actor(a),"TICKET_UPDATED","NEW","NEW",null);return get(a,id);}
    @Transactional public Map<String,Object> cancel(Authentication a,long id,Cancel c){ownedNew(a,id,c.version());db.update("UPDATE tickets SET status='CANCELLED',cancelled_at=UTC_TIMESTAMP(6),version=version+1 WHERE id=?",id);history(id,actor(a),"TICKET_CANCELLED","NEW","CANCELLED",c.reason().trim());return get(a,id);}
    private void history(long id,long user,String action,String old,String next,String reason){db.update("INSERT INTO ticket_histories(ticket_id,actor_id,action,old_status,new_status,reason,visibility) VALUES (?,?,?,?,?,?,'PUBLIC')",id,user,action,old,next,reason);}
}
