package com.smartdesk.auth;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;
import org.springframework.web.cors.*;
@Configuration @EnableMethodSecurity public class SecurityConfig {
 @Bean BCryptPasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(12);}
 @Bean SecretKeySpec jwtKey(@Value("${app.jwt.secret}") String secret){byte[] b=Base64.getDecoder().decode(secret);if(b.length<32)throw new IllegalArgumentException("JWT_SECRET must be >=32 bytes base64");return new SecretKeySpec(b,"HmacSHA256");}
 @Bean JwtEncoder jwtEncoder(SecretKeySpec key){return new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(key));}
 @Bean JwtDecoder jwtDecoder(SecretKeySpec key){var d=NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();d.setJwtValidator(JwtValidators.createDefaultWithIssuer("smartdesk"));return d;}
 @Bean UrlBasedCorsConfigurationSource cors(@Value("${app.web.url}") String web){var c=new CorsConfiguration();c.setAllowedOrigins(List.of(web));c.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS"));c.setAllowedHeaders(List.of("Authorization","Content-Type","X-XSRF-TOKEN","Idempotency-Key"));c.setAllowCredentials(true);var source=new UrlBasedCorsConfigurationSource();source.registerCorsConfiguration("/**",c);return source;}
 @Bean SecurityFilterChain security(HttpSecurity http,AuthService auth)throws Exception {var csrf=CookieCsrfTokenRepository.withHttpOnlyFalse();var handler=new CsrfTokenRequestAttributeHandler();http.cors(c -> c.configurationSource(cors("http://localhost:3000"))).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).csrf(c->c.csrfTokenRepository(csrf).csrfTokenRequestHandler(handler).requireCsrfProtectionMatcher(r->r.getMethod().equals("POST")&&List.of("/api/v1/auth/login","/api/v1/auth/refresh","/api/v1/auth/logout").contains(r.getServletPath()))).authorizeHttpRequests(a->a.requestMatchers("/actuator/health","/actuator/health/readiness","/api/v1/auth/csrf","/api/v1/auth/login","/api/v1/auth/refresh","/api/v1/auth/logout","/api/v1/auth/forgot-password","/api/v1/auth/reset-password","/api/v1/auth/activate-account").permitAll().requestMatchers("/api/v1/**").authenticated().anyRequest().denyAll()).oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(token->{try{long uid=Long.parseLong(token.getSubject());long sid=Long.parseLong(token.getClaimAsString("sid"));return new JwtAuthenticationToken(token,auth.authorities(uid,sid),Long.toString(uid));}catch(Exception e){throw new OAuth2AuthenticationException(new OAuth2Error("invalid_token"));}})));return http.build();}
}
