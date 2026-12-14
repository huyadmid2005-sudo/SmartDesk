package com.smartdesk.ticket;

import com.smartdesk.common.exception.BusinessException;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import java.io.*;
import java.nio.file.*;
import java.sql.Statement;
import java.util.*;
import java.util.zip.ZipFile;

@Service
public class CommunicationService {
    private final JdbcTemplate db;
    private final Path root;
    public CommunicationService(JdbcTemplate db,@Value("${app.upload.directory:./uploads}") String directory) {
        this.db=db; this.root=Path.of(directory).toAbsolutePath().normalize();
    }
    public record Comment(@NotBlank @Size(max=5000) String content,@NotNull @Pattern(regexp="PUBLIC|INTERNAL") String kind){}
    public record Download(Path path,String name){}
    private record Access(long user,long department,Map<String,Object> row,boolean owner,boolean support,boolean internal){}
    private BusinessException err(String c,String m,HttpStatus s){return new BusinessException(c,m,s);}
    private BusinessException missing(){return err("NOT_FOUND","Không tìm thấy dữ liệu.",HttpStatus.NOT_FOUND);}
    private boolean has(Authentication a,String p){return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals(p));}
    private long num(Object o){return ((Number)o).longValue();}
    private boolean same(Object o,long n){return o instanceof Number x&&x.longValue()==n;}
    private Map<String,Object> one(String q,Object... args){return db.queryForList(q,args).stream().findFirst().orElseThrow(this::missing);}
    private static final String MEMBERS=" FROM support_group_members m JOIN support_groups g ON g.id=m.group_id JOIN departments d ON d.id=g.department_id JOIN users u ON u.id=m.user_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE g.department_id=? AND g.active=1 AND d.active=1 AND d.is_support=1 AND u.status='ACTIVE' AND u.department_id=d.id AND ((m.member_type='MANAGER' AND r.code='SUPPORT_MANAGER') OR (m.member_type='AGENT' AND r.code='SUPPORT_AGENT' AND u.id=?)) ";
    private Access access(Authentication a,long id,boolean write){
        long user=Long.parseLong(a.getName());
        var t=one("SELECT t.id,t.requester_id,t.assignee_id,t.status,c.department_id FROM tickets t JOIN request_types rt ON rt.id=t.request_type_id JOIN categories c ON c.id=rt.category_id WHERE t.id=?"+(write?" FOR UPDATE":""),id);
        long dept=num(t.get("department_id"));
        boolean owner=has(a,"TICKET_VIEW_OWN")&&same(t.get("requester_id"),user);
        boolean support=has(a,"TICKET_VIEW_DEPARTMENT")&&db.queryForObject("SELECT COUNT(*)"+MEMBERS+" AND u.id=?",Long.class,dept,t.get("assignee_id"),user)>0;
        if(!owner&&!support)throw missing();
        return new Access(user,dept,t,owner,support,support&&has(a,"TICKET_INTERNAL_NOTE"));
    }
    private void writable(Access a){if(Set.of("CLOSED","CANCELLED").contains(a.row().get("status")))throw err("INVALID_TICKET_STATUS","Yêu cầu đã kết thúc.",HttpStatus.CONFLICT);}
    private long insert(String sql,Object... args){var key=new GeneratedKeyHolder();db.update(c->{var ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)ps.setObject(i+1,args[i]);return ps;},key);return Objects.requireNonNull(key.getKey()).longValue();}
    private void history(long id,Access a,String action,boolean internal){db.update("INSERT INTO ticket_histories(ticket_id,actor_id,action,old_status,new_status,visibility) VALUES(?,?,?,?,?,?)",id,a.user(),action,a.row().get("status"),a.row().get("status"),internal?"INTERNAL":"PUBLIC");}
    @Transactional(readOnly=true)
    public List<Map<String,Object>> comments(Authentication a,long id){var s=access(a,id,false);return db.queryForList("SELECT c.id,c.author_id AS authorId,u.full_name AS authorName,c.kind,c.content,c.created_at AS createdAt FROM ticket_comments c JOIN users u ON u.id=c.author_id WHERE c.ticket_id=?"+(s.internal()?"":" AND c.kind<>'INTERNAL'")+" ORDER BY c.id",id);}
    @Transactional
    public Map<String,Object> comment(Authentication a,long id,Comment r){var s=access(a,id,true);writable(s);boolean internal="INTERNAL".equals(r.kind());if(internal?!s.internal():!has(a,"TICKET_COMMENT"))throw err("ACCESS_DENIED","Không có quyền phản hồi.",HttpStatus.FORBIDDEN);long cid=insert("INSERT INTO ticket_comments(ticket_id,author_id,kind,content) VALUES(?,?,?,?)",id,s.user(),r.kind(),r.content().trim());history(id,s,internal?"INTERNAL_NOTE_ADDED":"COMMENT_ADDED",internal);
        if(!internal&&!same(s.row().get("requester_id"),s.user()))db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT id,?,'COMMENT_ADDED','Phản hồi mới','Yêu cầu có phản hồi mới.' FROM users WHERE id=? AND status='ACTIVE'",id,s.row().get("requester_id"));
        // Only notify current eligible support recipients; never put comment content in notification.
        db.update("INSERT INTO notifications(user_id,ticket_id,event_type,title,message) SELECT DISTINCT u.id,?,'COMMENT_ADDED','Cập nhật yêu cầu','Có nội dung trao đổi mới.'"+MEMBERS+" AND u.id<>? AND EXISTS(SELECT 1 FROM user_roles ur2 JOIN role_permissions rp ON rp.role_id=ur2.role_id JOIN permissions p ON p.id=rp.permission_id WHERE ur2.user_id=u.id AND p.code=?)",id,s.department(),s.row().get("assignee_id"),s.user(),internal?"TICKET_INTERNAL_NOTE":"TICKET_VIEW_DEPARTMENT");
        return one("SELECT id,kind,content,created_at AS createdAt FROM ticket_comments WHERE id=?",cid);
    }
    private String visibility(Access s){return s.internal()?"":" AND (c.kind IS NULL OR c.kind<>'INTERNAL')";}
    private static final String FILES=" FROM ticket_attachments f LEFT JOIN ticket_comments c ON c.id=f.comment_id AND c.ticket_id=f.ticket_id WHERE f.ticket_id=?";
    private static final String META="SELECT f.id,f.comment_id AS commentId,f.resolution_id AS resolutionId,f.uploader_id AS uploaderId,f.original_name AS originalName,f.mime_type AS mimeType,f.size_bytes AS sizeBytes,f.scan_status AS scanStatus,f.created_at AS createdAt";
    @Transactional(readOnly=true)
    public List<Map<String,Object>> files(Authentication a,long id){var s=access(a,id,false);return db.queryForList(META+FILES+visibility(s)+" ORDER BY f.id",id);}
    private Path path(String key){if(!key.matches("[0-9a-f-]{36}"))throw missing();return root.resolve(key);}
    private void cleanup(Path p){try{Files.deleteIfExists(p);}catch(IOException ex){/* reconcile orphan files using a restricted maintenance job */}}
    private String format(Path p,String name)throws IOException{
        String ext=name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.ROOT);
        byte[] b;try(var in=Files.newInputStream(p)){b=in.readNBytes(8);}
        if(ext.equals("png")&&Arrays.equals(b,new byte[]{(byte)137,80,78,71,13,10,26,10}))return "image/png";
        if(Set.of("jpg","jpeg").contains(ext)&&b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255)return "image/jpeg";
        if(ext.equals("pdf")&&b.length>=5&&new String(b,0,5,java.nio.charset.StandardCharsets.US_ASCII).equals("%PDF-"))return "application/pdf";
        if(Set.of("docx","xlsx").contains(ext)&&b.length>=4&&b[0]==80&&b[1]==75){try(var z=new ZipFile(p.toFile())){if(z.getEntry("[Content_Types].xml")!=null&&z.getEntry(ext.equals("docx")?"word/document.xml":"xl/workbook.xml")!=null&&z.getEntry(ext.equals("docx")?"word/vbaProject.bin":"xl/vbaProject.bin")==null)return ext.equals("docx")?"application/vnd.openxmlformats-officedocument.wordprocessingml.document":"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";}catch(java.util.zip.ZipException ex){/* invalid archive */}}
        throw err("INVALID_FILE_TYPE","Định dạng tệp không hợp lệ.",HttpStatus.BAD_REQUEST);
    }
    @Transactional
    public Map<String,Object> upload(Authentication a,long id,MultipartFile file,Long commentId,Long resolutionId){var s=access(a,id,true);writable(s);if(!has(a,"TICKET_COMMENT"))throw err("ACCESS_DENIED","Không có quyền tải tệp.",HttpStatus.FORBIDDEN);
        if(commentId!=null&&resolutionId!=null)throw err("INVALID_ATTACHMENT_PARENT","Chỉ chọn một nội dung liên kết.",HttpStatus.BAD_REQUEST);
        boolean internal=false;
        if(commentId!=null){var c=one("SELECT author_id,kind FROM ticket_comments WHERE ticket_id=? AND id=?",id,commentId);internal="INTERNAL".equals(c.get("kind"));if(!same(c.get("author_id"),s.user())||(internal&&!s.internal()))throw missing();}
        if(resolutionId!=null){var r=one("SELECT agent_id FROM ticket_resolutions WHERE ticket_id=? AND id=?",id,resolutionId);if(!s.support()||!same(r.get("agent_id"),s.user())||!"RESOLVED".equals(s.row().get("status")))throw missing();}
        if(db.queryForObject("SELECT COUNT(*) FROM ticket_attachments WHERE ticket_id=?",Long.class,id)>=5)throw err("ATTACHMENT_LIMIT","Tối đa 5 tệp mỗi yêu cầu.",HttpStatus.CONFLICT);
        if(file.isEmpty()||file.getSize()>10485760)throw err("INVALID_FILE_SIZE","Tệp phải từ 1 byte đến 10 MB.",HttpStatus.BAD_REQUEST);
        String name=Objects.toString(file.getOriginalFilename(),"").replace('\\','/');name=name.substring(name.lastIndexOf('/')+1);if(name.isBlank()||name.length()>255||name.chars().anyMatch(Character::isISOControl)||!name.contains("."))throw err("INVALID_FILE_NAME","Tên tệp không hợp lệ.",HttpStatus.BAD_REQUEST);
        String key=UUID.randomUUID().toString();Path p=path(key);
        try{Files.createDirectories(root);try(var in=file.getInputStream()){Files.copy(in,p);}long size=Files.size(p);if(size<1||size>10485760)throw err("INVALID_FILE_SIZE","Dung lượng không hợp lệ.",HttpStatus.BAD_REQUEST);String mime=format(p,name);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){@Override public void afterCompletion(int status){if(status!=STATUS_COMMITTED)cleanup(p);}});
            long fid=insert("INSERT INTO ticket_attachments(ticket_id,comment_id,resolution_id,uploader_id,original_name,storage_key,mime_type,size_bytes,scan_status) VALUES(?,?,?,?,?,?,?,?,'PENDING')",id,commentId,resolutionId,s.user(),name,key,mime,size);history(id,s,"ATTACHMENT_UPLOADED",internal);return one(META+FILES+" AND f.id=?",id,fid);
        }catch(IOException ex){cleanup(p);throw err("STORAGE_ERROR","Không thể lưu tệp.",HttpStatus.INTERNAL_SERVER_ERROR);}catch(RuntimeException ex){cleanup(p);throw ex;}
    }
    @Transactional(readOnly=true)
    public Download download(Authentication a,long id,long fid){var s=access(a,id,false);var f=one("SELECT f.storage_key,f.original_name,f.scan_status"+FILES+visibility(s)+" AND f.id=?",id,fid);if(!"CLEAN".equals(f.get("scan_status")))throw err("FILE_NOT_AVAILABLE","Tệp chưa được xác nhận an toàn.",HttpStatus.CONFLICT);Path p=path((String)f.get("storage_key"));if(!Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))throw missing();return new Download(p,(String)f.get("original_name"));}
    @Transactional
    public void delete(Authentication a,long id,long fid){var s=access(a,id,true);var f=one("SELECT f.storage_key,f.uploader_id,f.comment_id,f.resolution_id"+FILES+visibility(s)+" AND f.id=?",id,fid);if(!s.owner()||!same(f.get("uploader_id"),s.user()))throw missing();if(!"NEW".equals(s.row().get("status"))||f.get("comment_id")!=null||f.get("resolution_id")!=null)throw err("ATTACHMENT_LOCKED","Không thể xóa tệp thuộc lịch sử xử lý.",HttpStatus.CONFLICT);Path p=path((String)f.get("storage_key"));db.update("DELETE FROM ticket_attachments WHERE id=? AND ticket_id=?",fid,id);history(id,s,"ATTACHMENT_DELETED",false);TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){@Override public void afterCommit(){cleanup(p);}});}
}
