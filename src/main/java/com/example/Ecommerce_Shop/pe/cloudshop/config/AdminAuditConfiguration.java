package com.example.Ecommerce_Shop.pe.cloudshop.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.service.AuditLogService;

@Configuration
public class AdminAuditConfiguration implements WebMvcConfigurer {
    private final AuditLogService audit;
    private final UserRepository users;
    public AdminAuditConfiguration(AuditLogService audit, UserRepository users) { this.audit = audit; this.users = users; }
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
                if (java.util.Set.of("GET", "HEAD", "OPTIONS").contains(request.getMethod()) || request.getUserPrincipal() == null) return;
                var user = users.findByEmailAndEnabledTrue(request.getUserPrincipal().getName()).orElse(null);
                if (user == null || user.getRole() != com.example.Ecommerce_Shop.pe.cloudshop.model.User.Role.ADMIN) return;
                String route = request.getRequestURI().substring(request.getContextPath().length());
                try {
                    audit.record(user.getId(), request.getMethod(), "ADMIN", null, route,
                            limit(request.getRemoteAddr(), 45), limit(request.getHeader("User-Agent"), 500),
                            response.getStatus() < 400 && ex == null ? AuditLog.AuditResult.SUCCESS : AuditLog.AuditResult.FAILURE);
                } catch (RuntimeException failure) {
                    org.slf4j.LoggerFactory.getLogger(AdminAuditConfiguration.class).error("No se pudo registrar la acción administrativa", failure);
                }
            }
        }).addPathPatterns("/admin/**", "/api/admin/**");
    }
    private static String limit(String value, int max) { return value == null ? null : value.substring(0, Math.min(value.length(), max)); }
}
