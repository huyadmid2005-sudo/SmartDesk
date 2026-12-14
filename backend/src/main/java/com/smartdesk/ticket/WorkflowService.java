package com.smartdesk.ticket;

import com.smartdesk.common.exception.BusinessException;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class WorkflowService {
    private final JdbcTemplate db;
    private final TicketService tickets;
    public WorkflowService(JdbcTemplate db, TicketService tickets){this.db=db;this.tickets=tickets;}
    public record Version(@NotNull @PositiveOrZero Long version){}
    public record Info(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=2000) String content){}
    public record Resolve(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=5000) String resolution){}
    public record Reopen(@NotNull @PositiveOrZero Long version,@NotBlank @Size(max=2000) String reason){}
    private static final String MEMBERS=" FROM support_group_members m JOIN support_groups g ON g.id=m.group_id JOIN departments d ON d.id=g.department_id JOIN users u ON u.id=m.user_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE g.department_id=? AND g.active=1 AND d.active=1 AND d.is_support=1 AND u.status='ACTIVE' AND u.department_id=d.id AND m.member_type=? AND r.code=? ";
    private BusinessException error(String code,String msg,HttpStatus status){return new BusinessException(code,msg,status);}
    private long actor(Authentication a){return Long.parseLong(a.getName());}
    private long number(Map<String,Object> t,String key){return ((Number)t.get(key)).longValue();}
    private boolean same(Object val,long id){return val instanceof Number n && n.longValue()==id;}
    private boolean has(Authentication a,String p){return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals(p));}
    private Map<String,Object> row(long id,boolean lock){return db.queryForList("SELECT t.id,t.requester_id,t.assignee_id,t.status,t.version,c.department_id FROM tickets t JOIN request_types rt ON rt.id=t.request_type_id JOIN categories c ON c.id=rt.category_id WHERE t.id=?"+(lock?" FOR UPDATE":""),id).stream().findFirst().orElseThrow(()->error("TICKET_NOT_FOUND","Không tìm thấy yêu cầu.",HttpStatus.NOT_FOUND));}
    private boolean member(long user,long dept,String type){return db.queryForObject("SELECT COUNT(*)"+MEMBERS+" AND u.id=?",Long.class,dept,type,"SUPPORT_"+type,user)>0;}
    private void authorize(Authentication a,Map<String,Object> t,boolean owner){boolean ok=owner?same(t.get("requester_id"),actor(a)):same(t.get("assignee_id"),actor(a))&&has(a,"ROLE_SUPPORT_AGENT")&&member(actor(a),number(t,"department_id"),"AGENT");if(!ok)throw error("TICKET_NOT_FOUND","Không tìm thấy yêu cầu.",HttpStatus.NOT_FOUND);}
    private Map<String,Object> lock(Authentication a,long id,long version,String state,boolean owner){var before=row(id,false);authorize(a,before,owner);long dept=number(before,"department_id");db.queryForList("SELECT id FROM departments WHERE id=? FOR UPDATE",Long.class,dept);var t=row(id,true);authorize(a,t,owner);if(number(t,"department_id")!=dept||number(t,"version")!=version)throw error("VERSION_CONFLICT","Dữ liệu đã thay đổi. Vui lòng tải lại.",HttpStatus.CONFLICT);if(!state.equals(t.get("status")))throw error("INVALID_TICKET_STATUS","Không thể thực hiện tại trạng thái hiện tại.",HttpStatus.CONFLICT);return t;}
    private void history(Authentication a,long id,Map<String,Object> t,String action,String next,String reason){db.update("INSERT INTO ticket_histories(ticket_id,actor_id,action,old_status,new_status,reason,visibility) VALUES (?,?,?,?,?,?,'PUBLIC')",id,actor(a),action,t.get("status"),next,reason);}
    private void notifyUser(Object user,long id,String event,String message){if(user!=null)db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT id,?,?,?,? FROM users WHERE id=? AND status='ACTIVE'",id,event,"Cập nhật yêu cầu hỗ trợ",message,user);}
    private void notifyManagers(long dept,long id){db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT DISTINCT u.id,?,'TICKET_REOPENED','Yêu cầu mở lại','Có yêu cầu cần phân công lại.'"+MEMBERS,id,dept,"MANAGER","SUPPORT_MANAGER");}
    private Map<String,Object> result(long id){return db.queryForMap("SELECT id,ticket_code AS ticketCode,status,assignee_id AS assigneeId,version,first_accepted_at AS firstAcceptedAt,resolved_at AS resolvedAt,closed_at AS closedAt FROM v_ticket_overview WHERE id=?",id);}
    private void comment(Authentication a,long id,String kind,String content){db.update("INSERT INTO ticket_comments(ticket_id,author_id,kind,content) VALUES (?,?,?,?)",id,actor(a),kind,content.trim());}
    @Transactional public Map<String,Object> accept(Authentication a,long id,Version r){var t=lock(a,id,r.version(),"ASSIGNED",false);db.update("UPDATE tickets SET status='IN_PROGRESS',first_accepted_at=COALESCE(first_accepted_at,UTC_TIMESTAMP(6)),version=version+1 WHERE id=?",id);history(a,id,t,"TICKET_ACCEPTED","IN_PROGRESS",null);notifyUser(t.get("requester_id"),id,"TICKET_ACCEPTED","Yêu cầu đã được tiếp nhận.");return result(id);}
    @Transactional public Map<String,Object> requestInfo(Authentication a,long id,Info r){var t=lock(a,id,r.version(),"IN_PROGRESS",false);comment(a,id,"INFO_REQUEST",r.content());db.update("UPDATE tickets SET status='WAITING_FOR_INFO',version=version+1 WHERE id=?",id);history(a,id,t,"INFO_REQUESTED","WAITING_FOR_INFO",null);notifyUser(t.get("requester_id"),id,"INFO_REQUESTED","Vui lòng bổ sung thông tin.");return result(id);}
    @Transactional public Map<String,Object> provideInfo(Authentication a,long id,Info r){var t=lock(a,id,r.version(),"WAITING_FOR_INFO",true);comment(a,id,"INFO_RESPONSE",r.content());db.update("UPDATE tickets SET status='IN_PROGRESS',version=version+1 WHERE id=?",id);history(a,id,t,"INFO_PROVIDED","IN_PROGRESS",null);notifyUser(t.get("assignee_id"),id,"INFO_PROVIDED","Người gửi đã bổ sung thông tin.");return result(id);}
    @Transactional public Map<String,Object> resolve(Authentication a,long id,Resolve r){var t=lock(a,id,r.version(),"IN_PROGRESS",false);db.update("INSERT INTO ticket_resolutions(ticket_id,agent_id,resolution) VALUES (?,?,?)",id,actor(a),r.resolution().trim());db.update("UPDATE tickets SET status='RESOLVED',resolved_at=UTC_TIMESTAMP(6),version=version+1 WHERE id=?",id);history(a,id,t,"TICKET_RESOLVED","RESOLVED",null);notifyUser(t.get("requester_id"),id,"TICKET_RESOLVED","Vui lòng kiểm tra kết quả xử lý.");return result(id);}
    @Transactional public Map<String,Object> close(Authentication a,long id,Version r){var t=lock(a,id,r.version(),"RESOLVED",true);db.update("UPDATE tickets SET status='CLOSED',closed_at=UTC_TIMESTAMP(6),version=version+1 WHERE id=?",id);db.update("UPDATE ticket_assignments SET ended_at=UTC_TIMESTAMP(6) WHERE ticket_id=? AND ended_at IS NULL",id);history(a,id,t,"TICKET_CLOSED","CLOSED",null);notifyUser(t.get("assignee_id"),id,"TICKET_CLOSED","Người gửi đã xác nhận hoàn thành.");return result(id);}
    @Transactional public Map<String,Object> reopen(Authentication a,long id,Reopen r){var t=lock(a,id,r.version(),"RESOLVED",true);long dept=number(t,"department_id");Object old=t.get("assignee_id");boolean valid=old instanceof Number n&&member(n.longValue(),dept,"AGENT");String next=valid?"IN_PROGRESS":"NEW";db.update("UPDATE tickets SET status=?,assignee_id=?,resolved_at=NULL,version=version+1 WHERE id=?",next,valid?old:null,id);if(!valid){db.update("UPDATE ticket_assignments SET ended_at=UTC_TIMESTAMP(6) WHERE ticket_id=? AND ended_at IS NULL",id);notifyManagers(dept,id);}else notifyUser(old,id,"TICKET_REOPENED","Người gửi đã mở lại yêu cầu.");history(a,id,t,"TICKET_REOPENED",next,r.reason().trim());return result(id);}
    @Transactional(readOnly=true) public List<Map<String,Object>> resolutions(Authentication a,long id){tickets.get(a,id);return db.queryForList("SELECT id,agent_id AS agentId,resolution,created_at AS createdAt FROM ticket_resolutions WHERE ticket_id=? ORDER BY id",id);}
}
