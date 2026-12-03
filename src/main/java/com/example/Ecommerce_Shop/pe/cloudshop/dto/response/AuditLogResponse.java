package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog;

public record AuditLogResponse(
        Long id,
        Long userId,
        String action,
        String entityType,
        String entityId,
        String description,
        String ipAddress,
        String userAgent,
        AuditLog.AuditResult result,
        LocalDateTime createdAt
) {
    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getUser() == null ? null : log.getUser().getId(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDescription(),
                log.getIpAddress(),
                log.getUserAgent(),
                log.getResult(),
                log.getCreatedAt()
        );
    }
}
