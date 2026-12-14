package com.smartdesk.notification;
import com.smartdesk.common.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service
public class NotificationService {
    private final JdbcTemplate db;
    public NotificationService(JdbcTemplate db){this.db=db;}
    @Transactional(readOnly=true)
    public Map<String,Object> list(long uid,Boolean unread,int page,int size){
        if(page<0||size<1||size>100)throw new BusinessException("INVALID_PAGINATION","Phân trang không hợp lệ.",HttpStatus.BAD_REQUEST);
        String where=" WHERE user_id=?"+(unread==null?"":unread?" AND read_at IS NULL":" AND read_at IS NOT NULL");
        long total=db.queryForObject("SELECT COUNT(*) FROM notifications"+where,Long.class,uid);
        // Return generic labels, not stored text: access to a ticket may have been revoked.
        var rows=db.queryForList("SELECT id,ticket_id AS ticketId,event_type AS eventType,read_at AS readAt,created_at AS createdAt FROM notifications"+where+" ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?",uid,size,(long)page*size);
        return Map.of("content",rows,"page",page,"size",size,"totalElements",total,"totalPages",(total+size-1)/size);
    }
    @Transactional(readOnly=true)
    public long unread(long uid){return db.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id=? AND read_at IS NULL",Long.class,uid);}
    @Transactional
    public void read(long uid,long id){
        if(db.queryForObject("SELECT COUNT(*) FROM notifications WHERE id=? AND user_id=?",Long.class,id,uid)==0)throw new BusinessException("NOT_FOUND","Không tìm thấy thông báo.",HttpStatus.NOT_FOUND);
        db.update("UPDATE notifications SET read_at=COALESCE(read_at,UTC_TIMESTAMP(6)) WHERE id=? AND user_id=?",id,uid);
    }
    @Transactional
    public int readAll(long uid){return db.update("UPDATE notifications SET read_at=UTC_TIMESTAMP(6) WHERE user_id=? AND read_at IS NULL",uid);}
}
