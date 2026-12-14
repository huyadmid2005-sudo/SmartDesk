package com.smartdesk.ticket;
import com.smartdesk.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController
@RequestMapping("/api/v1")
public class AssignmentController {
    private final AssignmentService service;
    public AssignmentController(AssignmentService service){this.service=service;}
    private <T> ApiResponse<T> ok(T data){return ApiResponse.success("SUCCESS","Thành công.",data);}
    @PostMapping("/tickets/{id}/assign") @PreAuthorize("hasAuthority('TICKET_ASSIGN')")
    public ApiResponse<Map<String,Object>> assign(Authentication a,@PathVariable long id,@Valid @RequestBody AssignmentService.Assign r){return ok(service.assign(a,id,r));}
    @PostMapping("/tickets/{id}/reassign") @PreAuthorize("hasAuthority('TICKET_REASSIGN')")
    public ApiResponse<Map<String,Object>> reassign(Authentication a,@PathVariable long id,@Valid @RequestBody AssignmentService.Reassign r){return ok(service.reassign(a,id,r));}
    @PostMapping("/tickets/{id}/unassign") @PreAuthorize("hasAuthority('TICKET_REASSIGN')")
    public ApiResponse<Map<String,Object>> unassign(Authentication a,@PathVariable long id,@Valid @RequestBody AssignmentService.Reason r){return ok(service.unassign(a,id,r));}
    @PostMapping("/tickets/{id}/transfer") @PreAuthorize("hasAuthority('TICKET_TRANSFER')")
    public ApiResponse<Map<String,Object>> transfer(Authentication a,@PathVariable long id,@Valid @RequestBody AssignmentService.Transfer r){return ok(service.transfer(a,id,r));}
    @PatchMapping("/tickets/{id}/priority") @PreAuthorize("hasAuthority('TICKET_CHANGE_PRIORITY')")
    public ApiResponse<Map<String,Object>> priority(Authentication a,@PathVariable long id,@Valid @RequestBody AssignmentService.Priority r){return ok(service.priority(a,id,r));}
    @GetMapping("/tickets/{id}/assignments") @PreAuthorize("hasAuthority('TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<List<Map<String,Object>>> assignments(Authentication a,@PathVariable long id){return ok(service.assignments(a,id));}
    @GetMapping("/tickets/assignment-candidates") @PreAuthorize("hasAuthority('TICKET_ASSIGN') or hasAuthority('TICKET_REASSIGN')")
    public ApiResponse<List<Map<String,Object>>> candidates(Authentication a,@RequestParam long departmentId){return ok(service.workload(a,departmentId));}
}
