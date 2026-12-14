package com.smartdesk.supportgroup;

import com.smartdesk.common.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class SupportGroupController {
    private final SupportGroupService service;
    public SupportGroupController(SupportGroupService service) { this.service=service; }
    public record GroupRequest(@NotNull @Positive Long departmentId,@NotBlank @Size(max=100) String name) {}
    public record RenameRequest(@NotBlank @Size(max=100) String name) {}
    public record StatusRequest(@NotNull Boolean active) {}
    public record MembersRequest(@NotNull @Size(max=500) List<SupportGroupService.@NotNull MemberInput> members) {}
    private static final String ADMIN="hasRole('ADMIN') and hasAuthority('SUPPORT_GROUP_MANAGE')";
    private <T> ApiResponse<T> ok(T data) { return ApiResponse.success("SUCCESS","Thành công.",data); }
    @GetMapping("/support-groups") @PreAuthorize(ADMIN)
    public ApiResponse<List<SupportGroupService.Group>> list(@RequestParam(required=false) Long departmentId) { return ok(service.list(departmentId)); }
    @GetMapping("/support-groups/{id}") @PreAuthorize(ADMIN)
    public ApiResponse<SupportGroupService.Group> get(@PathVariable long id) { return ok(service.get(id)); }
    @PostMapping("/support-groups") @PreAuthorize(ADMIN) @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<Void> create(@Valid @RequestBody GroupRequest r) { service.create(r.departmentId(),r.name()); return ok(null); }
    @PutMapping("/support-groups/{id}") @PreAuthorize(ADMIN)
    public ApiResponse<Void> rename(@PathVariable long id,@Valid @RequestBody RenameRequest r) { service.rename(id,r.name()); return ok(null); }
    @PatchMapping("/support-groups/{id}/status") @PreAuthorize(ADMIN)
    public ApiResponse<Void> status(@PathVariable long id,@Valid @RequestBody StatusRequest r) { service.status(id,r.active()); return ok(null); }
    @GetMapping("/support-groups/{id}/members") @PreAuthorize(ADMIN)
    public ApiResponse<List<SupportGroupService.Member>> members(@PathVariable long id) { return ok(service.members(id)); }
    @PutMapping("/support-groups/{id}/members") @PreAuthorize(ADMIN)
    public ApiResponse<Void> members(@PathVariable long id,@Valid @RequestBody MembersRequest r) { service.replaceMembers(id,r.members()); return ok(null); }
    @GetMapping("/departments/{id}/agents") @PreAuthorize("hasRole('ADMIN') or (hasRole('SUPPORT_MANAGER') and hasAuthority('TICKET_ASSIGN'))")
    public ApiResponse<List<SupportGroupService.Member>> agents(@PathVariable long id,Authentication a) { boolean admin=a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals("ROLE_ADMIN")); return ok(service.agents(id,Long.parseLong(a.getName()),admin)); }
}

