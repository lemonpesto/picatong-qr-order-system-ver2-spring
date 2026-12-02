package lemon.qrordersystem.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean public SecurityContextRepository securityContextRepository() { return new HttpSessionSecurityContextRepository(); }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.ignoringRequestMatchers("/ws/**"))

                .requestCache(cache -> cache.disable())

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/js/**", "/images/**").permitAll()
                        .requestMatchers("/qr/**", "/error", "/health/**").permitAll()
                        .requestMatchers("/ws/**").permitAll()
                        .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/cart/**").hasRole("USER")
                        .anyRequest().authenticated()
                )

                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())

                .exceptionHandling(e -> e
                        // 로그인 안 된 사용자가 보호된 페이지 접근 시 QR 진입으로
                        .authenticationEntryPoint((req, res, ex) -> {
                            if (req.getRequestURI().startsWith(req.getContextPath() + "/api/")) {
                                writeApiError(res, 401, "Unauthorized", "QR로 다시 로그인해 주세요.", req.getRequestURI());
                            } else res.sendRedirect("/qr");
                        })
                        .accessDeniedHandler((req, res, ex) -> {
                            if (req.getRequestURI().startsWith(req.getContextPath() + "/api/")) {
                                var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                                int status = authentication == null || authentication instanceof org.springframework.security.authentication.AnonymousAuthenticationToken ? 401 : 403;
                                writeApiError(res, status, status == 401 ? "Unauthorized" : "Forbidden",
                                        status == 401 ? "QR로 다시 로그인해 주세요." : "권한 또는 CSRF 토큰을 확인해 주세요.", req.getRequestURI());
                            } else res.sendError(403);
                        })
                )

                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/qr"));
        return http.build();
    }
    private static void writeApiError(jakarta.servlet.http.HttpServletResponse response,
            int status, String error, String message, String path) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        new ObjectMapper().writeValue(response.getWriter(), Map.of(
                "status", status, "error", error, "code", status == 401 ? "UNAUTHORIZED" : "FORBIDDEN", "message", message, "path", path));
    }
}
