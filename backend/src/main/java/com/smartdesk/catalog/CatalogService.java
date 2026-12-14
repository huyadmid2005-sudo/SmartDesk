package com.smartdesk.catalog;

import com.smartdesk.common.exception.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.*;

@Service
public class CatalogService {
    private final JdbcTemplate db;
    public CatalogService(JdbcTemplate db) { this.db = db; }
    public record Category(Long id, Long departmentId, String name, boolean active) {}
    public record RequestType(Long id, Long categoryId, String name, boolean active) {}
    public record Priority(Long id, String code, String name, int sortOrder, boolean active) {}

    public List<Category> categories(Long departmentId, boolean all) {
        String sql = "SELECT c.* FROM categories c JOIN departments d ON d.id=c.department_id WHERE 1=1";
        if (!all) sql += " AND c.active=1 AND d.active=1 AND d.is_support=1";
        var args = new ArrayList<Object>();
        if (departmentId != null) { sql += " AND c.department_id=?"; args.add(departmentId); }
        return db.query(sql+" ORDER BY c.name", (r,n)->new Category(r.getLong("id"),r.getLong("department_id"),r.getString("name"),r.getBoolean("active")),args.toArray());
    }
    public List<RequestType> types(Long categoryId, boolean all) {
        String sql = "SELECT t.* FROM request_types t JOIN categories c ON c.id=t.category_id JOIN departments d ON d.id=c.department_id WHERE 1=1";
        if (!all) sql += " AND t.active=1 AND c.active=1 AND d.active=1 AND d.is_support=1";
        var args = new ArrayList<Object>();
        if (categoryId != null) { sql += " AND t.category_id=?"; args.add(categoryId); }
        return db.query(sql+" ORDER BY t.name", (r,n)->new RequestType(r.getLong("id"),r.getLong("category_id"),r.getString("name"),r.getBoolean("active")),args.toArray());
    }
    public List<Priority> priorities() {
        return db.query("SELECT * FROM priorities ORDER BY sort_order",(r,n)->new Priority(r.getLong("id"),r.getString("code"),r.getString("name"),r.getInt("sort_order"),r.getBoolean("active")));
    }
    @Transactional public void createCategory(long departmentId, String name) {
        requireSupportDepartment(departmentId);
        db.update("INSERT INTO categories(department_id,name) VALUES (?,?)",departmentId,name.trim());
    }
    @Transactional public void createType(long categoryId, String name) {
        requireActiveCategory(categoryId);
        db.update("INSERT INTO request_types(category_id,name) VALUES (?,?)",categoryId,name.trim());
    }
    @Transactional public void renameCategory(long id,String name) { require("categories",id); db.update("UPDATE categories SET name=? WHERE id=?",name.trim(),id); }
    @Transactional public void renameType(long id,String name) { require("request_types",id); db.update("UPDATE request_types SET name=? WHERE id=?",name.trim(),id); }
    @Transactional public void renamePriority(long id,String name) { require("priorities",id); db.update("UPDATE priorities SET name=? WHERE id=?",name.trim(),id); }
    @Transactional public void categoryStatus(long id,boolean active) {
        require("categories",id);
        if(active) requireSupportDepartment(db.queryForObject("SELECT department_id FROM categories WHERE id=?",Long.class,id));
        db.update("UPDATE categories SET active=? WHERE id=?",active,id);
    }
    @Transactional public void typeStatus(long id,boolean active) {
        require("request_types",id);
        if(active) requireActiveCategory(db.queryForObject("SELECT category_id FROM request_types WHERE id=?",Long.class,id));
        db.update("UPDATE request_types SET active=? WHERE id=?",active,id);
    }
    private void requireActiveCategory(long id) {
        require("categories",id);
        if(count("SELECT COUNT(*) FROM categories c JOIN departments d ON d.id=c.department_id WHERE c.id=? AND c.active=1 AND d.active=1 AND d.is_support=1",id)==0) throw error("CATEGORY_INACTIVE","Danh mục không khả dụng.",HttpStatus.CONFLICT);
    }
    private void requireSupportDepartment(long id) {
        require("departments",id);
        if(count("SELECT COUNT(*) FROM departments WHERE id=? AND active=1 AND is_support=1",id)==0) throw error("INVALID_SUPPORT_DEPARTMENT","Bộ phận hỗ trợ không khả dụng.",HttpStatus.CONFLICT);
    }
    private void require(String table,long id) {
        // table is supplied only by fixed internal calls, never by HTTP input.
        if(count("SELECT COUNT(*) FROM "+table+" WHERE id=?",id)==0) throw error("RESOURCE_NOT_FOUND","Không tìm thấy dữ liệu.",HttpStatus.NOT_FOUND);
    }
    private long count(String sql,Object... args) { return db.queryForObject(sql,Long.class,args); }
    private BusinessException error(String code,String message,HttpStatus status) { return new BusinessException(code,message,status); }
}
