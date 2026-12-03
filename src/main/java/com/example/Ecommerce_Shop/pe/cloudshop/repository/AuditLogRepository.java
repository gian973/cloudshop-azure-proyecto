package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user")
    Page<AuditLog> findAll(Pageable pageable);
    // Buscar registros de auditoría de un usuario.
    List<AuditLog> findByUserIdOrderByCreatedAtDesc(Long userId);

    // Buscar registros por tipo de acción.
    List<AuditLog> findByActionOrderByCreatedAtDesc(String action);

    // Buscar registros por resultado.
    List<AuditLog> findByResultOrderByCreatedAtDesc(
            AuditLog.AuditResult result
    );

    // Consultar registros dentro de un rango de fechas.
    List<AuditLog> findByCreatedAtBetweenOrderByCreatedAtDesc(
            LocalDateTime start,
            LocalDateTime end
    );

    // Consultar los últimos registros de auditoría.
    List<AuditLog> findTop50ByOrderByCreatedAtDesc();

    Page<AuditLog> findByUser_IdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    Page<AuditLog> findByActionOrderByCreatedAtDesc(
            String action,
            Pageable pageable
    );

    Page<AuditLog> findByResultOrderByCreatedAtDesc(
            AuditLog.AuditResult result,
            Pageable pageable
    );

    Page<AuditLog> findByCreatedAtBetweenOrderByCreatedAtDesc(
            LocalDateTime start,
            LocalDateTime end,
            Pageable pageable
    );

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user")
    Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
