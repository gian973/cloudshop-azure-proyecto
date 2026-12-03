package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.example.Ecommerce_Shop.pe.cloudshop.model.User;

public interface UserRepository extends JpaRepository<User, Long> {
      // Buscar un usuario por su correo electrónico.
    Optional<User> findByEmail(String email);

    // Verificar si un correo ya está registrado.
    boolean existsByEmail(String email);

    // Obtener usuarios por rol.
    List<User> findByRole(User.Role role);

    // Obtener usuarios habilitados.
    List<User> findByEnabledTrue();

    Page<User> findByEnabledTrue(Pageable pageable);

    Page<User> findByRole(User.Role role, Pageable pageable);

    // Buscar usuarios habilitados por correo.
    Optional<User> findByEmailAndEnabledTrue(String email);
    
}
