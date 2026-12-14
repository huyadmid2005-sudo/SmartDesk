package com.smartdesk.catalog;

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
public class CatalogController {
    private final CatalogService service;
    public CatalogController(CatalogService service) { this.service=service; }
    public record CategoryRequest(@NotNull @Positive Long departmentId,@NotBlank @Size(max=100) String name) {}
    public record TypeRequest(@NotNull @Positive Long categoryId,@NotBlank @Size(max=100) String name) {}
    public record RenameRequest(@NotBlank @Size(max=100) String name) {}
    public record StatusRequest(@NotNull Boolean active) {}
    private boolean admin(Authentication a) { return a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals("ROLE_ADMIN")); }
    private ApiResponse<Void> ok() { return ApiResponse.success("SUCCESS","Cập nhật dữ liệu thành công.",null); }
    @GetMapping("/categories")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('TICKET_CREATE')")
    public ApiResponse<List<CatalogService.Category>> categories(@RequestParam(required=false) Long departmentId, Authentication a) { return ApiResponse.success("SUCCESS","Thành công.",service.categories(departmentId,admin(a))); }
    @GetMapping("/request-types")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('TICKET_CREATE')")
    public ApiResponse<List<CatalogService.RequestType>> types(@RequestParam(required=false) Long categoryId, Authentication a) { return ApiResponse.success("SUCCESS","Thành công.",service.types(categoryId,admin(a))); }
    @GetMapping("/priorities")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('TICKET_CREATE')")
    public ApiResponse<List<CatalogService.Priority>> priorities() { return ApiResponse.success("SUCCESS","Thành công.",service.priorities()); }
    @PostMapping("/categories") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('CATEGORY_MANAGE')")
    public ApiResponse<Void> createCategory(@Valid @RequestBody CategoryRequest r) { service.createCategory(r.departmentId(),r.name()); return ok(); }
    @PutMapping("/categories/{id}")
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('CATEGORY_MANAGE')")
    public ApiResponse<Void> renameCategory(@PathVariable long id,@Valid @RequestBody RenameRequest r) { service.renameCategory(id,r.name()); return ok(); }
    @PatchMapping("/categories/{id}/status")
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('CATEGORY_MANAGE')")
    public ApiResponse<Void> categoryStatus(@PathVariable long id,@Valid @RequestBody StatusRequest r) { service.categoryStatus(id,r.active()); return ok(); }
    @PostMapping("/request-types") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('REQUEST_TYPE_MANAGE')")
    public ApiResponse<Void> createType(@Valid @RequestBody TypeRequest r) { service.createType(r.categoryId(),r.name()); return ok(); }
    @PutMapping("/request-types/{id}")
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('REQUEST_TYPE_MANAGE')")
    public ApiResponse<Void> renameType(@PathVariable long id,@Valid @RequestBody RenameRequest r) { service.renameType(id,r.name()); return ok(); }
    @PatchMapping("/request-types/{id}/status")
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('REQUEST_TYPE_MANAGE')")
    public ApiResponse<Void> typeStatus(@PathVariable long id,@Valid @RequestBody StatusRequest r) { service.typeStatus(id,r.active()); return ok(); }
    @PutMapping("/priorities/{id}")
    @PreAuthorize("hasRole('ADMIN') and hasAuthority('SYSTEM_CONFIG')")
    public ApiResponse<Void> renamePriority(@PathVariable long id,@Valid @RequestBody RenameRequest r) { service.renamePriority(id,r.name()); return ok(); }
}
