package com.smartdesk.ticket;

import com.smartdesk.common.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import jakarta.validation.constraints.*;

@Service
public class AssignmentService {
    private final JdbcTemplate db;
    public AssignmentService(JdbcTemplate db){this.db=db;}
    public record Assign(@NotNull @Positive Long assigneeId,@Size(max=1000) String note,@NotNull @PositiveOrZero Long version){}
    public record Reassign(@NotNull @Positive Long assigneeId,@NotBlank @Size(max=1000) String reason,@NotNull @PositiveOrZero Long version){}
    public record Reason(@NotBlank @Size(max=2000) String reason,@NotNull @PositiveOrZero Long version){}
    public record Transfer(@NotNull @Positive Long departmentId,@NotNull @Positive Long categoryId,@NotNull @Positive Long requestTypeId,@NotBlank @Size(max=2000) String reason,@NotNull @PositiveOrZero Long version){}
    public record Priority(@NotNull @Pattern(regexp="LOW|MEDIUM|HIGH|CRITICAL") String priority,@NotNull @PositiveOrZero Long version){}
    private static final Set<String> OPEN=Set.of("NEW","ASSIGNED","IN_PROGRESS","WAITING_FOR_INFO");
    private static final String MEMBERS=" FROM support_group_members m JOIN support_groups g ON g.id=m.group_id JOIN users u ON u.id=m.user_id JOIN departments d ON d.id=g.department_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE g.department_id=? AND g.active=1 AND d.active=1 AND d.is_support=1 AND u.status='ACTIVE' AND u.department_id=d.id AND m.member_type=? AND r.code=? ";
    private long actor(Authentication a){return Long.parseLong(a.getName());}
    private boolean has(Authentication a,String p){return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals(p));}
    private BusinessException err(String c,String m,HttpStatus s){return new BusinessException(c,m,s);}
    private long count(String sql,Object...args){return db.queryForObject(sql,Long.class,args);}
    private long num(Map<String,Object> t,String k){return ((Number)t.get(k)).longValue();}
    private boolean member(long user,long dept,String type){return count("SELECT COUNT(*)"+MEMBERS+" AND u.id=?",dept,type,"SUPPORT_"+type,user)>0;}
    private void manager(Authentication a,long dept){if(!has(a,"ROLE_SUPPORT_MANAGER")||!member(actor(a),dept,"MANAGER"))throw err("ACCESS_DENIED","Không thuộc phạm vi quản lý.",HttpStatus.FORBIDDEN);}
    private Map<String,Object> row(long id,boolean lock){return db.queryForList("SELECT t.id,t.status,t.version,t.assignee_id,t.requester_id,t.request_type_id,t.priority_id,c.department_id FROM tickets t JOIN request_types rt ON rt.id=t.request_type_id JOIN categories c ON c.id=rt.category_id WHERE t.id=?"+(lock?" FOR UPDATE":""),id).stream().findFirst().orElseThrow(()->err("TICKET_NOT_FOUND","Không tìm thấy yêu cầu.",HttpStatus.NOT_FOUND));}
    private void lockDept(long id){if(db.queryForList("SELECT id FROM departments WHERE id=? FOR UPDATE",Long.class,id).isEmpty())throw err("INVALID_DEPARTMENT","Phòng ban không tồn tại.",HttpStatus.BAD_REQUEST);}
    private Map<String,Object> locked(Authentication a,long id,long version,Long target,boolean allowAgent){
        var initial=row(id,false);long dept=num(initial,"department_id");
        if(!member(actor(a),dept,"MANAGER")&&!(allowAgent&&member(actor(a),dept,"AGENT")&&Objects.equals(initial.get("assignee_id"),actor(a))))throw err("TICKET_NOT_FOUND","Không tìm thấy yêu cầu.",HttpStatus.NOT_FOUND);
        var ids=new TreeSet<Long>();ids.add(dept);if(target!=null)ids.add(target);ids.forEach(this::lockDept);
        var t=row(id,true);if(num(t,"department_id")!=dept||num(t,"version")!=version)throw err("VERSION_CONFLICT","Dữ liệu đã thay đổi. Vui lòng tải lại.",HttpStatus.CONFLICT);
        if(!(allowAgent&&has(a,"ROLE_SUPPORT_AGENT")&&member(actor(a),dept,"AGENT")&&Objects.equals(t.get("assignee_id"),actor(a))))manager(a,dept);
        if(!OPEN.contains(t.get("status")))throw err("INVALID_TICKET_STATUS","Không thể điều phối yêu cầu tại trạng thái hiện tại.",HttpStatus.CONFLICT);return t;
    }
    private void requireState(Map<String,Object> t,String... states){if(!Arrays.asList(states).contains(t.get("status")))throw err("INVALID_TICKET_STATUS","Trạng thái không hợp lệ.",HttpStatus.CONFLICT);}
    private void end(long id){db.update("UPDATE ticket_assignments SET ended_at=UTC_TIMESTAMP(6) WHERE ticket_id=? AND ended_at IS NULL",id);}
    private void notifyUser(Object user,long id,String event,String message){if(user!=null)db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT id,?,?,?,? FROM users WHERE id=? AND status='ACTIVE'",id,event,"Cập nhật yêu cầu hỗ trợ",message,user);}
    private void notifyManagers(long dept,long id){db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT DISTINCT u.id,?,'TICKET_TRANSFERRED','Yêu cầu chuyển đến','Có yêu cầu cần phân công.'"+MEMBERS,id,dept,"MANAGER","SUPPORT_MANAGER");}
    private void history(long id,Authentication a,Map<String,Object> t,String action,String next,String reason,Object assignee,long type,long priority){
        db.update("INSERT INTO ticket_histories(ticket_id,actor_id,action,old_status,new_status,old_values,new_values,reason,visibility) VALUES (?,?,?,?,?,JSON_OBJECT('assigneeId',?,'requestTypeId',?,'priorityId',?),JSON_OBJECT('assigneeId',?,'requestTypeId',?,'priorityId',?),?,'INTERNAL')",id,actor(a),action,t.get("status"),next,t.get("assignee_id"),t.get("request_type_id"),t.get("priority_id"),assignee,type,priority,reason);
        db.update("INSERT INTO ticket_histories(ticket_id,actor_id,action,old_status,new_status,visibility) VALUES (?,?,?,?,?,'PUBLIC')",id,actor(a),action,t.get("status"),next);
    }
    private Map<String,Object> result(long id){return db.queryForMap("SELECT id,ticket_code AS ticketCode,assignee_id AS assigneeId,department_id AS departmentId,category_id AS categoryId,request_type_id AS requestTypeId,priority_code AS priority,status,version FROM v_ticket_overview WHERE id=?",id);}
    private Map<String,Object> assignTo(Authentication a,long id,Map<String,Object> t,long agent,String note,String action){
        if(!member(agent,num(t,"department_id"),"AGENT"))throw err("INVALID_ASSIGNEE","Người xử lý không hợp lệ.",HttpStatus.BAD_REQUEST);
        if(Objects.equals(t.get("assignee_id"),agent))throw err("SAME_ASSIGNEE","Hãy chọn người xử lý khác.",HttpStatus.BAD_REQUEST);
        end(id);db.update("UPDATE tickets SET assignee_id=?,status='ASSIGNED',version=version+1 WHERE id=?",agent,id);
        db.update("INSERT INTO ticket_assignments(ticket_id,assigned_by,assignee_id,note) VALUES (?,?,?,?)",id,actor(a),agent,note);
        history(id,a,t,action,"ASSIGNED",note,agent,num(t,"request_type_id"),num(t,"priority_id"));
        notifyUser(agent,id,action,"Bạn được giao yêu cầu hỗ trợ.");notifyUser(t.get("assignee_id"),id,action,"Yêu cầu đã được điều phối lại.");notifyUser(t.get("requester_id"),id,action,"Yêu cầu đã được phân công.");return result(id);
    }
    @Transactional public Map<String,Object> assign(Authentication a,long id,Assign r){var t=locked(a,id,r.version(),null,false);requireState(t,"NEW");return assignTo(a,id,t,r.assigneeId(),r.note(),"TICKET_ASSIGNED");}
    @Transactional public Map<String,Object> reassign(Authentication a,long id,Reassign r){var t=locked(a,id,r.version(),null,false);requireState(t,"ASSIGNED","IN_PROGRESS","WAITING_FOR_INFO");return assignTo(a,id,t,r.assigneeId(),r.reason().trim(),"TICKET_REASSIGNED");}
    @Transactional public Map<String,Object> unassign(Authentication a,long id,Reason r){var t=locked(a,id,r.version(),null,false);requireState(t,"ASSIGNED");end(id);db.update("UPDATE tickets SET assignee_id=NULL,status='NEW',version=version+1 WHERE id=?",id);history(id,a,t,"TICKET_UNASSIGNED","NEW",r.reason(),null,num(t,"request_type_id"),num(t,"priority_id"));notifyUser(t.get("assignee_id"),id,"TICKET_UNASSIGNED","Phân công đã được thu hồi.");notifyUser(t.get("requester_id"),id,"TICKET_UNASSIGNED","Yêu cầu đang chờ phân công lại.");return result(id);}
    @Transactional public Map<String,Object> transfer(Authentication a,long id,Transfer r){var t=locked(a,id,r.version(),r.departmentId(),false);if(num(t,"department_id")==r.departmentId())throw err("SAME_DEPARTMENT","Hãy chọn bộ phận khác.",HttpStatus.BAD_REQUEST);
        if(count("SELECT COUNT(*) FROM request_types rt JOIN categories c ON c.id=rt.category_id JOIN departments d ON d.id=c.department_id WHERE rt.id=? AND c.id=? AND d.id=? AND rt.active=1 AND c.active=1 AND d.active=1 AND d.is_support=1",r.requestTypeId(),r.categoryId(),r.departmentId())==0)throw err("INVALID_CATALOG","Danh mục không hợp lệ.",HttpStatus.BAD_REQUEST);
        if(count("SELECT COUNT(*)"+MEMBERS,r.departmentId(),"MANAGER","SUPPORT_MANAGER")==0)throw err("NO_TARGET_MANAGER","Bộ phận mới chưa có Manager hợp lệ.",HttpStatus.CONFLICT);
        end(id);db.update("UPDATE tickets SET request_type_id=?,assignee_id=NULL,status='NEW',version=version+1 WHERE id=?",r.requestTypeId(),id);history(id,a,t,"TICKET_TRANSFERRED","NEW",r.reason(),null,r.requestTypeId(),num(t,"priority_id"));notifyManagers(r.departmentId(),id);notifyUser(t.get("assignee_id"),id,"TICKET_TRANSFERRED","Yêu cầu đã được chuyển bộ phận.");notifyUser(t.get("requester_id"),id,"TICKET_TRANSFERRED","Yêu cầu đã được chuyển bộ phận.");return result(id);}
    @Transactional public Map<String,Object> priority(Authentication a,long id,Priority r){var t=locked(a,id,r.version(),null,true);long p=db.queryForList("SELECT id FROM priorities WHERE code=? AND active=1",Long.class,r.priority()).stream().findFirst().orElseThrow(()->err("INVALID_PRIORITY","Mức ưu tiên không hợp lệ.",HttpStatus.BAD_REQUEST));db.update("UPDATE tickets SET priority_id=?,version=version+1 WHERE id=?",p,id);history(id,a,t,"TICKET_PRIORITY_CHANGED",(String)t.get("status"),null,t.get("assignee_id"),num(t,"request_type_id"),p);notifyUser(t.get("requester_id"),id,"TICKET_PRIORITY_CHANGED","Mức độ ưu tiên đã thay đổi.");return result(id);}
    @Transactional(readOnly=true) public List<Map<String,Object>> workload(Authentication a,long dept){manager(a,dept);return db.queryForList("SELECT DISTINCT u.id AS userId,u.full_name AS fullName,(SELECT COUNT(*) FROM tickets t WHERE t.assignee_id=u.id AND t.status NOT IN ('CLOSED','CANCELLED')) AS activeTickets"+MEMBERS+" ORDER BY activeTickets,fullName",dept,"AGENT","SUPPORT_AGENT");}
    @Transactional(readOnly=true) public List<Map<String,Object>> assignments(Authentication a,long id){var t=row(id,false);long dept=num(t,"department_id");if(!has(a,"TICKET_VIEW_DEPARTMENT")||!(member(actor(a),dept,"MANAGER")||(member(actor(a),dept,"AGENT")&&Objects.equals(t.get("assignee_id"),actor(a)))))throw err("TICKET_NOT_FOUND","Không tìm thấy yêu cầu.",HttpStatus.NOT_FOUND);return db.queryForList("SELECT id,assigned_by AS assignedBy,assignee_id AS assigneeId,note,assigned_at AS assignedAt,ended_at AS endedAt FROM ticket_assignments WHERE ticket_id=? ORDER BY id",id);}
}
