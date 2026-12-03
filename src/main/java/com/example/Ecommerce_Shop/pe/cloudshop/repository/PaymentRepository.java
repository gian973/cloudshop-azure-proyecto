package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Payment;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "order")
    Page<Payment> findAll(Pageable pageable);

    List<Payment> findByOrder_IdOrderByCreatedAtDesc(Long orderId);

    Page<Payment> findByOrder_IdOrderByCreatedAtDesc(
            Long orderId,
            Pageable pageable
    );

    Optional<Payment> findByProviderPaymentId(String providerPaymentId);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    Optional<Payment> findByWebhookEventId(String webhookEventId);

    boolean existsByWebhookEventId(String webhookEventId);

    List<Payment> findByWebhookEventIdIsNotNullOrderByCreatedAtDesc();

    Page<Payment> findByWebhookEventIdIsNotNullOrderByCreatedAtDesc(
            Pageable pageable
    );

    List<Payment> findByStatusOrderByCreatedAtDesc(Payment.PaymentStatus status);

    Page<Payment> findByStatusOrderByCreatedAtDesc(
            Payment.PaymentStatus status,
            Pageable pageable
    );
}
