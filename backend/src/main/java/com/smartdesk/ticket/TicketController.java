package com.smartdesk.ticket;
import com.smartdesk.common.response.ApiResponse;
import com.smartdesk.common.response.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {
    private final TicketService service;
    public TicketController(TicketService service){this.service=service;}
    @PostMapping @PreAuthorize("hasAuthority('TICKET_CREATE')")
    public ResponseEntity<ApiResponse<Map<String,Object>>> create(Authentication a,@Valid @RequestBody TicketService.Input input,@RequestHeader(value="Idempotency-Key",required=false) String key){var r=service.create(a,input,key);return ResponseEntity.status(r.replay()?200:201).body(ApiResponse.success(r.replay()?"TICKET_REPLAYED":"TICKET_CREATED","Thành công.",r.ticket()));}
    @GetMapping("/my") @PreAuthorize("hasAuthority('TICKET_VIEW_OWN')")
    public ApiResponse<PageResponse<Map<String,Object>>> my(Authentication a,@RequestParam(required=false) String keyword,@RequestParam(required=false) TicketStatus status,@RequestParam(required=false) Long departmentId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success("SUCCESS","Thành công.",service.list(a,true,false,keyword,status,departmentId,page,size));}
    @GetMapping @PreAuthorize("hasAuthority('TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<PageResponse<Map<String,Object>>> queue(Authentication a,@RequestParam(required=false) String keyword,@RequestParam(required=false) TicketStatus status,@RequestParam(required=false) Long departmentId,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ApiResponse.success("SUCCESS","Thành công.",service.list(a,false,true,keyword,status,departmentId,page,size));}
    @GetMapping("/{id}") @PreAuthorize("hasAnyAuthority('TICKET_VIEW_OWN','TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<Map<String,Object>> get(Authentication a,@PathVariable long id){return ApiResponse.success("SUCCESS","Thành công.",service.get(a,id));}
    @GetMapping("/{id}/histories") @PreAuthorize("hasAuthority('TICKET_VIEW_HISTORY')")
    public ApiResponse<List<Map<String,Object>>> histories(Authentication a,@PathVariable long id){return ApiResponse.success("SUCCESS","Thành công.",service.histories(a,id));}
    @PutMapping("/{id}") @PreAuthorize("hasAuthority('TICKET_UPDATE_OWN')")
    public ApiResponse<Map<String,Object>> edit(Authentication a,@PathVariable long id,@Valid @RequestBody TicketService.Edit input){return ApiResponse.success("TICKET_UPDATED","Cập nhật thành công.",service.edit(a,id,input));}
    @PostMapping("/{id}/cancel") @PreAuthorize("hasAuthority('TICKET_CANCEL')")
    public ApiResponse<Map<String,Object>> cancel(Authentication a,@PathVariable long id,@Valid @RequestBody TicketService.Cancel input){return ApiResponse.success("TICKET_CANCELLED","Hủy thành công.",service.cancel(a,id,input));}
}
