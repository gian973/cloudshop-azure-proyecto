package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Payment;

public record PaymentStatusResponse(
        Long paymentId,
        String orderNumber,
        Payment.PaymentStatus status,
        LocalDateTime updatedAt
) {
    public static PaymentStatusResponse from(Payment payment) {
        return new PaymentStatusResponse(
                payment.getId(),
                payment.getOrder().getOrderNumber(),
                payment.getStatus(),
                payment.getUpdatedAt()
        );
    }
}
