package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.AuditLogRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditLogService(
            AuditLogRepository auditLogRepository,
            UserRepository userRepository
    ) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public AuditLog record(
            Long userId,
            String action,
            String entityType,
            String entityId,
            String description,
            String ipAddress,
            String userAgent,
            AuditLog.AuditResult result
    ) {
        if (action == null || action.isBlank() || result == null) {
            throw new IllegalArgumentException("Acción y resultado son obligatorios");
        }
        User user = userId == null ? null : userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", userId));
        AuditLog log = new AuditLog();
        log.setUser(user);
        log.setAction(action.trim());
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setDescription(sanitize(description));
        log.setIpAddress(ipAddress);
        log.setUserAgent(userAgent);
        log.setResult(result);
        return auditLogRepository.save(log);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AuditLog> findByUser(Long userId, Pageable pageable) {
        return auditLogRepository.findByUser_IdOrderByCreatedAtDesc(userId, pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AuditLog> findByAction(String action, Pageable pageable) {
        return auditLogRepository.findByActionOrderByCreatedAtDesc(action, pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AuditLog> findByResult(AuditLog.AuditResult result, Pageable pageable) {
        return auditLogRepository.findByResultOrderByCreatedAtDesc(result, pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AuditLog> findByDateRange(
            LocalDateTime from,
            LocalDateTime to,
            Pageable pageable
    ) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("El rango de fechas no es válido");
        }
        return auditLogRepository.findByCreatedAtBetweenOrderByCreatedAtDesc(from, to, pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AuditLog> latest(Pageable pageable) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc(pageable);
    }

    private String sanitize(String description) {
        if (description == null) {
            return null;
        }
        return description.replaceAll(
                "(?i)(password|token|secret|cvv|cardNumber)\\s*[:=]\\s*[^,;\\s]+",
                "$1=[REDACTED]"
        );
    }
}
