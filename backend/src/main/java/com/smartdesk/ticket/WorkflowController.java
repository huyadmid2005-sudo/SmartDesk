package com.smartdesk.ticket;
import com.smartdesk.common.response.ApiResponse;
import com.smartdesk.common.response.PageResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/v1/tickets")
public class WorkflowController {
    private final WorkflowService service;
    private final org.springframework.jdbc.core.JdbcTemplate db;
    public WorkflowController(WorkflowService service,org.springframework.jdbc.core.JdbcTemplate db){this.service=service;this.db=db;}
    private <T> ApiResponse<T> ok(T data){return ApiResponse.success("SUCCESS","Thành công.",data);}
    @PostMapping("/{id}/accept") @PreAuthorize("hasAuthority('TICKET_ACCEPT')")
    public ApiResponse<Map<String,Object>> accept(Authentication a,@PathVariable long id,@Valid @RequestBody WorkflowService.Version r){return ok(service.accept(a,id,r));}
    @PostMapping("/{id}/request-info") @PreAuthorize("hasAuthority('TICKET_REQUEST_INFO')")
    public ApiResponse<Map<String,Object>> requestInfo(Authentication a,@PathVariable long id,@Valid @RequestBody WorkflowService.Info r){return ok(service.requestInfo(a,id,r));}
    @PostMapping("/{id}/provide-info") @PreAuthorize("hasAuthority('TICKET_PROVIDE_INFO')")
    public ApiResponse<Map<String,Object>> provideInfo(Authentication a,@PathVariable long id,@Valid @RequestBody WorkflowService.Info r){return ok(service.provideInfo(a,id,r));}
    @PostMapping("/{id}/resolve") @PreAuthorize("hasAuthority('TICKET_RESOLVE')")
    public ApiResponse<Map<String,Object>> resolve(Authentication a,@PathVariable long id,@Valid @RequestBody WorkflowService.Resolve r){return ok(service.resolve(a,id,r));}
    @PostMapping("/{id}/close") @PreAuthorize("hasAuthority('TICKET_CLOSE')")
    public ApiResponse<Map<String,Object>> close(Authentication a,@PathVariable long id,@Valid @RequestBody WorkflowService.Version r){return ok(service.close(a,id,r));}
    @PostMapping("/{id}/reopen") @PreAuthorize("hasAuthority('TICKET_REOPEN')")
    public ApiResponse<Map<String,Object>> reopen(Authentication a,@PathVariable long id,@Valid @RequestBody WorkflowService.Reopen r){return ok(service.reopen(a,id,r));}
    @GetMapping("/{id}/resolutions") @PreAuthorize("hasAnyAuthority('TICKET_VIEW_OWN','TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<List<Map<String,Object>>> resolutions(Authentication a,@PathVariable long id){return ok(service.resolutions(a,id));}
    @GetMapping("/assigned-to-me") @PreAuthorize("hasRole('SUPPORT_AGENT') and hasAuthority('TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<PageResponse<Map<String,Object>>> assigned(Authentication a,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){
        if(page<0||size<1||size>100)throw new com.smartdesk.common.exception.BusinessException("INVALID_PAGINATION","Phân trang không hợp lệ.",org.springframework.http.HttpStatus.BAD_REQUEST);
        long user=Long.parseLong(a.getName());
        String where=" FROM v_ticket_overview v WHERE v.assignee_id=? AND EXISTS(SELECT 1 FROM support_group_members m JOIN support_groups g ON g.id=m.group_id JOIN departments d ON d.id=g.department_id JOIN users u ON u.id=m.user_id WHERE m.user_id=? AND m.member_type='AGENT' AND g.department_id=v.department_id AND g.active=1 AND d.active=1 AND d.is_support=1 AND u.department_id=d.id AND u.status='ACTIVE')";
        long total=db.queryForObject("SELECT COUNT(*)"+where,Long.class,user,user);
        var rows=db.queryForList("SELECT v.id,v.ticket_code AS ticketCode,v.title,v.status,v.version,v.department_id AS departmentId"+where+" ORDER BY v.id DESC LIMIT ? OFFSET ?",user,user,size,(long)page*size);
        int pages=(int)Math.ceil((double)total/size);
        return ok(new PageResponse<>(rows,page,size,total,pages,page==0,page>=pages-1));
    }
}
