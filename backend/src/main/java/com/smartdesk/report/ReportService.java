package com.smartdesk.report;

import com.smartdesk.common.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly=true)
public class ReportService {
    private final JdbcTemplate db;
    private static final ZoneId ZONE=ZoneId.of("Asia/Ho_Chi_Minh");
    public ReportService(JdbcTemplate db){this.db=db;}
    private record Scope(String where,List<Object> args){}
    private record Period(LocalDate from,LocalDate to,LocalDateTime start,LocalDateTime end){}
    private boolean has(Authentication a,String p){return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals(p));}
    private long uid(Authentication a){return Long.parseLong(a.getName());}
    private BusinessException bad(String msg){return new BusinessException("INVALID_REPORT_FILTER",msg,HttpStatus.BAD_REQUEST);}
    private BusinessException denied(){return new BusinessException("ACCESS_DENIED","Bạn không có quyền xem báo cáo này.",HttpStatus.FORBIDDEN);}
    private Period period(LocalDate from,LocalDate to){
        LocalDate today=LocalDate.now(ZONE);
        if(to==null)to=today;
        if(from==null)from=to.withDayOfMonth(1);
        if(from.isAfter(to)||to.isAfter(today)||ChronoUnit.DAYS.between(from,to)>365||from.getYear()<1000)throw bad("Khoảng thời gian báo cáo không hợp lệ (tối đa 366 ngày, không vượt ngày hiện tại).");
        return new Period(from,to,LocalDateTime.ofInstant(from.atStartOfDay(ZONE).toInstant(),ZoneOffset.UTC),LocalDateTime.ofInstant(to.plusDays(1).atStartOfDay(ZONE).toInstant(),ZoneOffset.UTC));
    }
    private Scope scope(Authentication a,Long dept){
        List<Object> args=new ArrayList<>(); String where;
        if(has(a,"ROLE_DIRECTOR")&&has(a,"REPORT_VIEW_ALL"))where="1=1";
        else if(has(a,"ROLE_SUPPORT_MANAGER")&&has(a,"REPORT_VIEW_DEPARTMENT")){
            where="""
                EXISTS (SELECT 1 FROM support_group_members m JOIN support_groups g ON g.id=m.group_id
                JOIN departments d ON d.id=g.department_id JOIN users u ON u.id=m.user_id
                JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id
                WHERE m.user_id=? AND m.member_type='MANAGER' AND r.code='SUPPORT_MANAGER'
                AND g.active=1 AND d.active=1 AND d.is_support=1 AND u.status='ACTIVE' AND u.department_id=d.id
                AND g.department_id=t.department_id)
                """; args.add(uid(a));
            if(dept!=null && db.queryForObject("""
                SELECT COUNT(*) FROM support_group_members m JOIN support_groups g ON g.id=m.group_id
                JOIN departments d ON d.id=g.department_id JOIN users u ON u.id=m.user_id
                WHERE m.user_id=? AND m.member_type='MANAGER' AND g.department_id=? AND g.active=1
                AND d.active=1 AND d.is_support=1 AND u.status='ACTIVE' AND u.department_id=d.id
                """,Long.class,uid(a),dept)==0)throw denied();
        }else throw denied();
        if(dept!=null){if(dept<=0)throw bad("Mã phòng ban không hợp lệ.");where+=" AND t.department_id=?";args.add(dept);}
        return new Scope(where,args);
    }
    private Scope own(Authentication a){if(!has(a,"TICKET_VIEW_OWN"))throw denied();return new Scope("t.requester_id=?",List.of(uid(a)));}
    private Scope work(Authentication a){
        if(!has(a,"ROLE_SUPPORT_AGENT")||!has(a,"TICKET_VIEW_DEPARTMENT"))throw denied();
        return new Scope("""
            t.assignee_id=? AND EXISTS (SELECT 1 FROM support_group_members m JOIN support_groups g ON g.id=m.group_id
            JOIN departments d ON d.id=g.department_id JOIN users u ON u.id=m.user_id
            WHERE m.user_id=t.assignee_id AND m.member_type='AGENT' AND g.department_id=t.department_id
            AND g.active=1 AND d.active=1 AND d.is_support=1 AND u.status='ACTIVE' AND u.department_id=d.id)
            """,List.of(uid(a)));
    }
    private List<Map<String,Object>> query(String select, String joins, Scope s, Period p,String suffix){
        var args=new ArrayList<>(s.args());args.add(p.start());args.add(p.end());
        return db.queryForList("SELECT "+select+" FROM v_ticket_overview t "+joins+" WHERE ("+s.where()+") AND t.created_at>=? AND t.created_at<? "+suffix,args.toArray());
    }
    private Map<String,Object> overview(Scope s,Period p){
        var result=new LinkedHashMap<>(query("""
            COUNT(*) AS totalCreated,
            COALESCE(SUM(t.status='CLOSED'),0) AS cohortClosed,
            ROUND(100.0*SUM(t.status='CLOSED')/NULLIF(COUNT(*),0),2) AS completionRate,
            ROUND(AVG(TIMESTAMPDIFF(SECOND,t.created_at,t.first_accepted_at))/60.0,2) AS avgResponseMinutes,
            ROUND(AVG(CASE WHEN t.status IN ('RESOLVED','CLOSED') THEN TIMESTAMPDIFF(SECOND,t.created_at,t.resolved_at) END)/60.0,2) AS avgResolutionMinutes,
            COALESCE(SUM(EXISTS(SELECT 1 FROM ticket_histories h WHERE h.ticket_id=t.id AND h.action='TICKET_REOPENED')),0) AS reopenedTickets,
            COALESCE(SUM(EXISTS(SELECT 1 FROM ticket_resolutions r WHERE r.ticket_id=t.id)),0) AS everResolvedTickets
            ""","",s,p,"").getFirst());
        var args=new ArrayList<>(s.args());args.add(p.start());args.add(p.end());
        result.put("closedInPeriod",db.queryForObject("SELECT COUNT(*) FROM v_ticket_overview t WHERE ("+s.where()+") AND t.closed_at>=? AND t.closed_at<?",Long.class,args.toArray()));
        result.put("currentStatus",db.queryForList("SELECT status,COUNT(*) AS total FROM v_ticket_overview t WHERE ("+s.where()+") GROUP BY status",s.args().toArray()));
        result.put("fromDate",p.from());result.put("toDate",p.to());result.put("timeZone",ZONE.toString());
        long resolved=((Number)result.get("everResolvedTickets")).longValue();long reopened=((Number)result.get("reopenedTickets")).longValue();
        result.put("reopenRate",resolved==0?null:Math.round(10000.0*reopened/resolved)/100.0);
        return result;
    }
    public Map<String,Object> myOverview(Authentication a,LocalDate f,LocalDate t){return overview(own(a),period(f,t));}
    public Map<String,Object> myWork(Authentication a,LocalDate f,LocalDate t){return overview(work(a),period(f,t));}
    public Map<String,Object> overview(Authentication a,Long d,LocalDate f,LocalDate t){return overview(scope(a,d),period(f,t));}
    public List<Map<String,Object>> breakdown(Authentication a,Long d,LocalDate f,LocalDate t,String kind){
        Scope s=scope(a,d);Period p=period(f,t);
        return switch(kind){
            case "request-type"->query("t.request_type_id AS requestTypeId,t.request_type_name AS name,COUNT(*) AS count","",s,p,"GROUP BY t.request_type_id,t.request_type_name ORDER BY count DESC");
            case "status"->query("t.status,COUNT(*) AS total","",s,p,"GROUP BY t.status ORDER BY t.status");
            case "department"->query("t.department_id AS departmentId,t.department_name AS departmentName,COUNT(*) AS total","",s,p,"GROUP BY t.department_id,t.department_name ORDER BY total DESC");
            case "priority"->query("t.priority_code AS priority,COUNT(*) AS total","",s,p,"GROUP BY t.priority_code ORDER BY total DESC");
            case "agent"->query("u.id AS userId,u.full_name AS fullName,COUNT(*) AS total,COALESCE(SUM(t.status='CLOSED'),0) AS closed,COALESCE(SUM(t.status NOT IN ('CLOSED','CANCELLED')),0) AS unfinishedInCohort,ROUND(AVG(r.score),2) AS averageRating","JOIN users u ON u.id=t.assignee_id LEFT JOIN ticket_ratings r ON r.ticket_id=t.id",s,p,"GROUP BY u.id,u.full_name ORDER BY total DESC");
            case "trend"->query("DATE(DATE_ADD(t.created_at, INTERVAL 7 HOUR)) AS day,COUNT(*) AS created,COALESCE(SUM(t.status='CLOSED'),0) AS cohortClosed","",s,p,"GROUP BY day ORDER BY day");
            default->throw bad("Loại báo cáo không hợp lệ.");
        };
    }
    public Map<String,Object> resolutionTime(Authentication a,Long d,LocalDate f,LocalDate t){return query("COUNT(t.first_accepted_at) AS responseSamples,COUNT(CASE WHEN t.status IN ('RESOLVED','CLOSED') THEN t.resolved_at END) AS resolutionSamples,ROUND(AVG(TIMESTAMPDIFF(SECOND,t.created_at,t.first_accepted_at))/60.0,2) AS avgResponseMinutes,ROUND(AVG(CASE WHEN t.status IN ('RESOLVED','CLOSED') THEN TIMESTAMPDIFF(SECOND,t.created_at,t.resolved_at) END)/60.0,2) AS avgResolutionMinutes","",scope(a,d),period(f,t),"").getFirst();}
    public Map<String,Object> satisfaction(Authentication a,Long d,LocalDate f,LocalDate t){return query("""
        COUNT(r.id) AS totalRatings,ROUND(AVG(r.score),2) AS averageRating,
        COALESCE(SUM(r.score>=4),0) AS satisfiedCount,ROUND(100.0*SUM(r.score>=4)/NULLIF(COUNT(r.id),0),2) AS csat,
        COALESCE(SUM(t.status='CLOSED'),0) AS closedCount,
        ROUND(100.0*COUNT(r.id)/NULLIF(SUM(t.status='CLOSED'),0),2) AS ratingRate,
        COALESCE(SUM(r.score=1),0) AS stars1,COALESCE(SUM(r.score=2),0) AS stars2,COALESCE(SUM(r.score=3),0) AS stars3,COALESCE(SUM(r.score=4),0) AS stars4,COALESCE(SUM(r.score=5),0) AS stars5
        ""","LEFT JOIN ticket_ratings r ON r.ticket_id=t.id",scope(a,d),period(f,t),"").getFirst();}
}
