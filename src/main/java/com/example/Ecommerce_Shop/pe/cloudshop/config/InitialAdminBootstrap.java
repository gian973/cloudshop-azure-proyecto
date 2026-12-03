package com.example.Ecommerce_Shop.pe.cloudshop.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.core.env.Environment;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

/** Creates an initial admin only when both credentials are explicitly configured. */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class InitialAdminBootstrap implements CommandLineRunner {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Environment environment;

    public InitialAdminBootstrap(UserRepository users, PasswordEncoder encoder, Environment environment) {
        this.users = users;
        this.encoder = encoder;
        this.environment = environment;
    }

    @Override
    public void run(String... args) {
        String email = environment.getProperty("ADMIN_EMAIL");
        String password = environment.getProperty("ADMIN_PASSWORD");
        if ((email == null || email.isBlank()) && (password == null || password.isBlank())) {
            return;
        }
        if (email == null || password == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
                || password.length() < 12) {
            throw new IllegalArgumentException("ADMIN_EMAIL y ADMIN_PASSWORD (mínimo 12 caracteres) son obligatorios juntos");
        }
        var existing = users.findByEmail(email);
        if (existing.isPresent()) {
            if (existing.get().getRole() != User.Role.ADMIN) {
                throw new IllegalArgumentException("ADMIN_EMAIL pertenece a un cliente; elige otro correo");
            }
            // An existing admin password is never reset at startup.
            return;
        }
        User admin = new User();
        admin.setFullName("Administrador");
        admin.setEmail(email);
        admin.setPassword(encoder.encode(password));
        admin.setRole(User.Role.ADMIN);
        admin.setEnabled(true);
        try {
            users.save(admin);
        } catch (DataIntegrityViolationException conflict) {
            // Two replicas can bootstrap concurrently against the same database.
            // Accept only the admin that the other replica just committed.
            var concurrent = users.findByEmail(email);
            if (concurrent.isEmpty() || concurrent.get().getRole() != User.Role.ADMIN) {
                throw conflict;
            }
        }
    }
}
