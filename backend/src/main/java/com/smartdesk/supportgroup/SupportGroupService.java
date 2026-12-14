package com.smartdesk.supportgroup;

import com.smartdesk.common.exception.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class SupportGroupService {
    private final JdbcTemplate db;
    public SupportGroupService(JdbcTemplate db) { this.db=db; }
    public record Group(long id,long departmentId,String name,boolean active) {}
    public record Member(long userId,String fullName,String memberType) {}
    public record MemberInput(Long userId,String memberType) {}
    public List<Group> list(Long departmentId) {
        return db.query("SELECT * FROM support_groups WHERE (? IS NULL OR department_id=?) ORDER BY name",(r,n)->new Group(r.getLong("id"),r.getLong("department_id"),r.getString("name"),r.getBoolean("active")),departmentId,departmentId);
    }
    public Group get(long id) { return db.query("SELECT * FROM support_groups WHERE id=?",(r,n)->new Group(r.getLong("id"),r.getLong("department_id"),r.getString("name"),r.getBoolean("active")),id).stream().findFirst().orElseThrow(()->error("GROUP_NOT_FOUND","Không tìm thấy nhóm hỗ trợ.",HttpStatus.NOT_FOUND)); }
    public List<Member> members(long id) { get(id); return db.query("SELECT m.user_id,u.full_name,m.member_type FROM support_group_members m JOIN users u ON u.id=m.user_id WHERE m.group_id=? ORDER BY u.full_name",(r,n)->new Member(r.getLong(1),r.getString(2),r.getString(3)),id); }
    @Transactional public void create(long dept,String name) { lockDepartment(dept); requireSupport(dept); db.update("INSERT INTO support_groups(department_id,name) VALUES (?,?)",dept,name.trim()); }
    @Transactional public void rename(long id,String name) { Group g=get(id); lockDepartment(g.departmentId()); db.update("UPDATE support_groups SET name=? WHERE id=?",name.trim(),id); }
    @Transactional public void status(long id,boolean active) {
        Group g=get(id); lockDepartment(g.departmentId()); g=get(id);
        if(active) requireSupport(g.departmentId());
        else for(Member m:members(id)) if(m.memberType().equals("AGENT")) guardRemoval(g,m.userId());
        db.update("UPDATE support_groups SET active=? WHERE id=?",active,id);
    }
    @Transactional public void replaceMembers(long id,List<MemberInput> inputs) {
        Group g=get(id); lockDepartment(g.departmentId()); g=get(id); requireSupport(g.departmentId());
        if(!g.active()) throw error("GROUP_INACTIVE","Nhóm đã ngừng hoạt động.",HttpStatus.CONFLICT);
        Set<Long> ids=new HashSet<>(); Set<Long> agents=new HashSet<>();
        for(MemberInput m:inputs) {
            if(m==null || m.userId()==null || !Set.of("AGENT","MANAGER").contains(Objects.toString(m.memberType(),"")) || !ids.add(m.userId())) throw error("INVALID_MEMBER","Thành viên không hợp lệ hoặc bị trùng.",HttpStatus.BAD_REQUEST);
            if(count("SELECT COUNT(*) FROM users u JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE u.id=? AND u.status='ACTIVE' AND u.department_id=? AND r.code=?",m.userId(),g.departmentId(),"SUPPORT_"+m.memberType())==0) throw error("INVALID_MEMBER_ROLE","Thành viên phải hoạt động, cùng phòng ban và có vai trò phù hợp.",HttpStatus.BAD_REQUEST);
            if(m.memberType().equals("AGENT")) agents.add(m.userId());
        }
        for(Member m:members(id)) if(m.memberType().equals("AGENT")&&!agents.contains(m.userId())) guardRemoval(g,m.userId());
        db.update("DELETE FROM support_group_members WHERE group_id=?",id);
        for(MemberInput m:inputs) db.update("INSERT INTO support_group_members(group_id,user_id,member_type) VALUES (?,?,?)",id,m.userId(),m.memberType());
    }
    public List<Member> agents(long dept,long actor,boolean admin) {
        if(!admin && count("SELECT COUNT(*) FROM support_group_members m JOIN support_groups g ON g.id=m.group_id WHERE m.user_id=? AND m.member_type='MANAGER' AND g.active=1 AND g.department_id=?",actor,dept)==0) throw error("ACCESS_DENIED","Không thuộc phạm vi quản lý.",HttpStatus.FORBIDDEN);
        return db.query("SELECT DISTINCT u.id,u.full_name FROM users u JOIN support_group_members m ON m.user_id=u.id JOIN support_groups g ON g.id=m.group_id JOIN departments d ON d.id=g.department_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE g.department_id=? AND g.active=1 AND d.active=1 AND d.is_support=1 AND m.member_type='AGENT' AND u.status='ACTIVE' AND u.department_id=d.id AND r.code='SUPPORT_AGENT' ORDER BY u.full_name",(r,n)->new Member(r.getLong(1),r.getString(2),"AGENT"),dept);
    }
    private void guardRemoval(Group g,long userId) {
        if(count("SELECT COUNT(*) FROM support_group_members m JOIN support_groups s ON s.id=m.group_id WHERE m.user_id=? AND m.member_type='AGENT' AND s.department_id=? AND s.active=1 AND s.id<>?",userId,g.departmentId(),g.id())>0) return;
        if(count("SELECT COUNT(*) FROM v_ticket_overview WHERE assignee_id=? AND department_id=? AND status NOT IN ('CLOSED','CANCELLED')",userId,g.departmentId())>0) throw error("MEMBER_HAS_ACTIVE_TICKETS","Nhân viên còn yêu cầu chưa kết thúc.",HttpStatus.CONFLICT);
    }
    private void lockDepartment(long id) { if(db.queryForList("SELECT id FROM departments WHERE id=? FOR UPDATE",Long.class,id).isEmpty()) throw error("DEPARTMENT_NOT_FOUND","Không tìm thấy phòng ban.",HttpStatus.NOT_FOUND); }
    private void requireSupport(long id) { if(count("SELECT COUNT(*) FROM departments WHERE id=? AND active=1 AND is_support=1",id)==0) throw error("INVALID_SUPPORT_DEPARTMENT","Bộ phận hỗ trợ không khả dụng.",HttpStatus.CONFLICT); }
    private long count(String sql,Object... args) { return db.queryForObject(sql,Long.class,args); }
    private BusinessException error(String code,String msg,HttpStatus status) { return new BusinessException(code,msg,status); }
}
