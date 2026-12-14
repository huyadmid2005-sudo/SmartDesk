package com.smartdesk.ticket;
import com.smartdesk.common.response.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/v1/tickets/{id}/rating")
public class RatingController {
    private final RatingService service;
    public RatingController(RatingService service){this.service=service;}
    @GetMapping @PreAuthorize("hasAnyAuthority('TICKET_VIEW_OWN','TICKET_VIEW_DEPARTMENT')")
    public ApiResponse<Map<String,Object>> get(Authentication a,@PathVariable long id){return ApiResponse.success("SUCCESS","Thành công.",service.get(a,id));}
    @PostMapping @PreAuthorize("hasAuthority('TICKET_RATE')")
    public ResponseEntity<ApiResponse<Map<String,Object>>> create(Authentication a,@PathVariable long id,@Valid @RequestBody RatingService.Rating r){return ResponseEntity.status(201).body(ApiResponse.success("TICKET_RATED","Đánh giá thành công.",service.create(a,id,r)));}
}
