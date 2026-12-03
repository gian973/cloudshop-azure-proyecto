package com.example.Ecommerce_Shop.pe.cloudshop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class WebSecurityConfiguration {

    @Bean
    SecurityFilterChain webSecurity(HttpSecurity http,
            com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository users) throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/", "/catalog", "/shop", "/shop/**", "/products/*", "/register", "/login", "/css/**", "/error",
                                "/api/shop-config",
                                "/api/csrf", "/api/register", "/api/products", "/api/products/*", "/api/products/*/reviews", "/api/categories",
                                "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/admin/**", "/api/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .formLogin(form -> form.loginPage("/login")
                        .usernameParameter("email")
                        .defaultSuccessUrl("/catalog", false)
                        .permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    if (request.getRequestURI().startsWith(request.getContextPath() + "/api/")) {
                        response.setStatus(401);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"success\":false,\"message\":\"Autenticación requerida\",\"status\":401}");
                    } else {
                        new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login")
                                .commence(request, response, exception);
                    }
                }))
                .addFilterBefore(new com.example.Ecommerce_Shop.pe.cloudshop.security.AccountStatusFilter(users),
                        org.springframework.security.web.access.intercept.AuthorizationFilter.class)
                .build();
    }
}
