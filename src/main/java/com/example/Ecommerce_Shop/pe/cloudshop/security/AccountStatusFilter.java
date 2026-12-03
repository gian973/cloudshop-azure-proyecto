package com.example.Ecommerce_Shop.pe.cloudshop.security;

import java.io.IOException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

/** Revalidates persisted sessions after an admin disables an account or changes a role. */
public class AccountStatusFilter extends OncePerRequestFilter {
    private final UserRepository users;
    public AccountStatusFilter(UserRepository users) { this.users = users; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
            var user = users.findByEmailAndEnabledTrue(auth.getName()).orElse(null);
            if (user == null) {
                new SecurityContextLogoutHandler().logout(request, response, auth);
            } else {
                var authorities = java.util.List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
                if (!auth.getAuthorities().equals(authorities)) {
                    var updated = UsernamePasswordAuthenticationToken.authenticated(auth.getPrincipal(), null, authorities);
                    updated.setDetails(auth.getDetails());
                    SecurityContextHolder.getContext().setAuthentication(updated);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
