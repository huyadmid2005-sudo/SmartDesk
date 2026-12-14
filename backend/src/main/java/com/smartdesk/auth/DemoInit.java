package com.smartdesk.auth;
import org.springframework.boot.ApplicationRunner;import org.springframework.context.annotation.*;import org.springframework.beans.factory.annotation.Value;import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
@Configuration @Profile("dev") public class DemoInit {
 @Bean ApplicationRunner demoAccounts(JdbcTemplate db, BCryptPasswordEncoder encoder,@Value("${DEV_INIT_ACCOUNTS:false}") boolean enabled,@Value("${DEV_PASSWORD:}") String password){return args->{if(!enabled)return;if(password.length()<12||password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)throw new IllegalStateException("DEV_PASSWORD must be 12+ chars, <=72 bytes");String hash=encoder.encode(password);db.update("UPDATE users SET status='ACTIVE',password_hash=? WHERE status='PENDING' AND password_hash IS NULL AND email LIKE '%@smartdesk.example' AND id BETWEEN 1 AND 12",hash);};}
}
