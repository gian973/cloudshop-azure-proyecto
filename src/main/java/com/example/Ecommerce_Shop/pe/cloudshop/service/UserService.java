package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserProfile register(String fullName, String email, String rawPassword) {
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("El correo ya está registrado");
        }
        User user = new User();
        user.setFullName(requireText(fullName, "Nombre"));
        user.setEmail(requireText(email, "Correo"));
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("La contraseña es obligatoria");
        }
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(User.Role.CLIENTE);
        user.setEnabled(true);
        return UserProfile.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#id)")
    public UserProfile findById(Long id) {
        return UserProfile.from(getUser(id));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isCurrentEmail(#email)")
    public Optional<UserProfile> findByEmail(String email) {
        return userRepository.findByEmail(email).map(UserProfile::from);
    }

    @Transactional(readOnly = true)
    public boolean emailExists(String email) {
        return userRepository.existsByEmail(email);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#id)")
    public UserProfile updateProfile(Long id, String fullName, String email) {
        User user = getUser(id);
        String normalizedEmail = requireText(email, "Correo");
        if (!user.getEmail().equalsIgnoreCase(normalizedEmail)
                && userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateResourceException("El correo ya está registrado");
        }
        user.setFullName(requireText(fullName, "Nombre"));
        user.setEmail(normalizedEmail);
        return UserProfile.from(userRepository.save(user));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#id)")
    public void disableAccount(Long id) {
        User user = getUser(id);
        user.setEnabled(false);
        userRepository.save(user);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void enableAccount(Long id) {
        User user = getUser(id);
        user.setEnabled(true);
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<UserProfile> findByRole(User.Role role, Pageable pageable) {
        return userRepository.findByRole(role, pageable).map(UserProfile::from);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<UserProfile> findEnabled(Pageable pageable) {
        return userRepository.findByEnabledTrue(pageable).map(UserProfile::from);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public UserProfile changeRole(Long id, User.Role role) {
        User user = getUser(id);
        user.setRole(java.util.Objects.requireNonNull(role, "El rol es obligatorio"));
        return UserProfile.from(userRepository.save(user));
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", id));
    }

    @Transactional
    @PreAuthorize("@userAccessPolicy.isOwner(#id)")
    public void changePassword(Long id, String currentPassword, String newPassword) {
        User user = getUser(id);
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("La contraseña actual es incorrecta");
        }
        if (newPassword == null || newPassword.length() < 10 || newPassword.length() > 72
                || !newPassword.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).+$")) {
            throw new IllegalArgumentException("La nueva contraseña debe tener entre 10 y 72 caracteres, mayúscula, minúscula, número y símbolo");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }

    private String requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalArgumentException(field + " es obligatorio");
        }
        return value.trim();
    }

    public record UserProfile(
            Long id,
            String fullName,
            String email,
            User.Role role,
            boolean enabled,
            LocalDateTime createdAt
    ) {
        private static UserProfile from(User user) {
            return new UserProfile(
                    user.getId(),
                    user.getFullName(),
                    user.getEmail(),
                    user.getRole(),
                    user.isEnabled(),
                    user.getCreatedAt()
            );
        }
    }
}
