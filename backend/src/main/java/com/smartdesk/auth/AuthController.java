package com.smartdesk.auth;
import com.smartdesk.common.response.ApiResponse;import java.util.*;import org.springframework.beans.factory.annotation.Value;import org.springframework.http.*;import org.springframework.security.core.Authentication;import org.springframework.security.web.csrf.CsrfToken;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/v1/auth") public class AuthController {
 final AuthService auth;final boolean secure;AuthController(AuthService auth,@Value("${app.cookie.secure}") boolean secure){this.auth=auth;this.secure=secure;}
 private <T> ApiResponse<T> ok(T data){return ApiResponse.success("SUCCESS","Thành công.",data);}
 private ResponseEntity<?> cookie(AuthService.Session s){return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,cookieValue(s.refresh(),604800)).body(ok(s.data()));}
 private String cookieValue(String raw,long age){return ResponseCookie.from("smartdesk_refresh",raw).httpOnly(true).secure(secure).sameSite("Lax").path("/api/v1/auth").maxAge(age).build().toString();}
 @GetMapping("/csrf") public ApiResponse<?> csrf(CsrfToken token){return ok(Map.of("headerName",token.getHeaderName(),"token",token.getToken()));}
 @PostMapping("/login") public ResponseEntity<?> login(@RequestBody Map<String,String> b){return cookie(auth.login(b.get("email"),b.get("password")));}
 @PostMapping("/refresh") public ResponseEntity<?> refresh(@CookieValue(name="smartdesk_refresh",required=false) String raw){return cookie(auth.refresh(raw));}
 @PostMapping("/logout") public ResponseEntity<?> logout(@CookieValue(name="smartdesk_refresh",required=false) String raw){auth.logout(raw);return ResponseEntity.ok().header(HttpHeaders.SET_COOKIE,cookieValue("",0)).body(ok(null));}
 @PostMapping("/forgot-password") public ApiResponse<?> forgot(@RequestBody Map<String,String> b){auth.forgot(b.get("email"));return ok(null);}
 @PostMapping("/reset-password") public ApiResponse<?> reset(@RequestBody Map<String,String> b){auth.reset(b.get("token"),b.get("newPassword"),b.get("confirmPassword"),"RESET");return ok(null);}
 @PostMapping("/activate-account") public ApiResponse<?> activate(@RequestBody Map<String,String> b){auth.reset(b.get("token"),b.get("newPassword"),b.get("confirmPassword"),"ACTIVATION");return ok(null);}
 @PutMapping("/change-password") public ApiResponse<?> change(Authentication a,@RequestBody Map<String,String> b){auth.change(Long.parseLong(a.getName()),b.get("currentPassword"),b.get("newPassword"),b.get("confirmPassword"));return ok(null);}
}
