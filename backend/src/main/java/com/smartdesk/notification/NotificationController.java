package com.smartdesk.notification;
import com.smartdesk.common.response.ApiResponse;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service){this.service=service;}
    private long uid(Authentication a){return Long.parseLong(a.getName());}
    private <T> ApiResponse<T> ok(T data){return ApiResponse.success("SUCCESS","Thành công.",data);}
    @GetMapping public ApiResponse<Map<String,Object>> list(Authentication a,@RequestParam(required=false) Boolean unread,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return ok(service.list(uid(a),unread,page,size));}
    @GetMapping("/unread-count") public ApiResponse<Map<String,Long>> unread(Authentication a){return ok(Map.of("unreadCount",service.unread(uid(a))));}
    @PatchMapping("/{id}/read") public ApiResponse<Void> read(Authentication a,@PathVariable long id){service.read(uid(a),id);return ok(null);}
    @PatchMapping("/read-all") public ApiResponse<Map<String,Integer>> readAll(Authentication a){return ok(Map.of("updated",service.readAll(uid(a))));}
}
