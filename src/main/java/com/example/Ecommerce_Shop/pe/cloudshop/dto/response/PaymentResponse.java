package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Payment;

public record PaymentResponse(
        Long id,
        Long orderId,
        Payment.PaymentProvider provider,
        String providerPaymentId,
        BigDecimal amount,
        String currency,
        Payment.PaymentStatus status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getOrder().getId(),
                payment.getProvider(),
                payment.getProviderPaymentId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }
}
