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
public class RatingService {
    private final JdbcTemplate db;
    public RatingService(JdbcTemplate db) { this.db = db; }
    public record Rating(@NotNull @Min(1) @Max(5) Integer score,
                         @Size(max=1000) String comment) {}
    private BusinessException missing() { return new BusinessException("NOT_FOUND", "Không tìm thấy yêu cầu.", HttpStatus.NOT_FOUND); }
    private boolean has(Authentication a,String p) { return a.getAuthorities().stream().anyMatch(x -> x.getAuthority().equals(p)); }
    private boolean same(Object o,long n) { return o instanceof Number x && x.longValue()==n; }
    private Map<String,Object> ticket(long id,boolean lock) {
        return db.queryForList("SELECT t.requester_id,t.assignee_id,t.status,c.department_id FROM tickets t JOIN request_types rt ON rt.id=t.request_type_id JOIN categories c ON c.id=rt.category_id WHERE t.id=?"+(lock?" FOR UPDATE":""),id).stream().findFirst().orElseThrow(this::missing);
    }
    private boolean support(Authentication a,Map<String,Object> t,long uid) {
        return has(a,"TICKET_VIEW_DEPARTMENT") && db.queryForObject("""
            SELECT COUNT(*) FROM support_group_members m
            JOIN support_groups g ON g.id=m.group_id
            JOIN departments d ON d.id=g.department_id
            JOIN users u ON u.id=m.user_id
            JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id
            WHERE g.department_id=? AND g.active=1 AND d.active=1 AND d.is_support=1
            AND u.status='ACTIVE' AND u.department_id=d.id AND u.id=?
            AND ((m.member_type='MANAGER' AND r.code='SUPPORT_MANAGER')
            OR (m.member_type='AGENT' AND r.code='SUPPORT_AGENT' AND u.id=?))
            """,Long.class,t.get("department_id"),uid,t.get("assignee_id"))>0;
    }
    private Map<String,Object> result(long id) {
        return db.queryForList("SELECT id,ticket_id AS ticketId,score,comment,created_at AS createdAt FROM ticket_ratings WHERE ticket_id=?",id).stream().findFirst().orElseThrow(this::missing);
    }
    @Transactional(readOnly=true)
    public Map<String,Object> get(Authentication a,long id) {
        var t=ticket(id,false); long uid=Long.parseLong(a.getName());
        if (!(has(a,"TICKET_VIEW_OWN") && same(t.get("requester_id"),uid)) && !support(a,t,uid)) throw missing();
        return result(id);
    }
    @Transactional
    public Map<String,Object> create(Authentication a,long id,Rating r) {
        var t=ticket(id,true); long uid=Long.parseLong(a.getName());
        if (!same(t.get("requester_id"),uid)) throw missing();
        if (!"CLOSED".equals(t.get("status"))) throw new BusinessException("INVALID_TICKET_STATUS","Chỉ đánh giá yêu cầu đã đóng.",HttpStatus.CONFLICT);
        if (db.queryForObject("SELECT COUNT(*) FROM ticket_ratings WHERE ticket_id=?",Long.class,id)>0) throw new BusinessException("ALREADY_RATED","Yêu cầu đã được đánh giá.",HttpStatus.CONFLICT);
        db.update("INSERT INTO ticket_ratings(ticket_id,score,comment) VALUES(?,?,?)",id,r.score(),r.comment()==null?null:r.comment().trim());
        db.update("INSERT INTO ticket_histories(ticket_id,actor_id,action,old_status,new_status,visibility) VALUES(?,?,'TICKET_RATED','CLOSED','CLOSED','PUBLIC')",id,uid);
        if(t.get("assignee_id")!=null) db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT id,?,'TICKET_RATED','Yêu cầu đã được đánh giá','Bạn có một đánh giá mới.' FROM users WHERE id=? AND status='ACTIVE' AND id<>?",id,t.get("assignee_id"),uid);
        return result(id);
    }
}
