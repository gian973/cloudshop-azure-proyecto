package com.example.Ecommerce_Shop.pe.cloudshop.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.Ecommerce_Shop.pe.cloudshop.config.InitialAdminBootstrap;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

class InitialAdminBootstrapTests {
    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final InitialAdminBootstrap bootstrap = new InitialAdminBootstrap(users, encoder,
            new MockEnvironment().withProperty("ADMIN_EMAIL", "admin@example.com")
                    .withProperty("ADMIN_PASSWORD", "Only-for-bootstrap-tests-123!"));

    private User user(User.Role role) {
        User user = new User();
        user.setRole(role);
        return user;
    }

    @Test
    void acceptsAdminCreatedByAnotherReplica() {
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.empty(), Optional.of(user(User.Role.ADMIN)));
        when(users.save(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate email"));
        assertDoesNotThrow(() -> bootstrap.run());
    }

    @Test
    void doesNotHideOtherIntegrityFailures() {
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(users.save(any(User.class))).thenThrow(new DataIntegrityViolationException("database constraint"));
        assertThrows(DataIntegrityViolationException.class, () -> bootstrap.run());
    }

    @Test
    void neverResetsAnExistingAdminPassword() {
        when(users.findByEmail("admin@example.com")).thenReturn(Optional.of(user(User.Role.ADMIN)));
        assertDoesNotThrow(() -> bootstrap.run());
        verify(users, never()).save(any(User.class));
        verify(encoder, never()).encode(any());
    }
}
