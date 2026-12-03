package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.PaymentException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Payment;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.PaymentRepository;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final CustomerOrderRepository orderRepository;

    public PaymentService(
            PaymentRepository paymentRepository,
            CustomerOrderRepository orderRepository
    ) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public Payment createPendingPayment(Long orderId, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("La clave de idempotencia es obligatoria");
        }
        idempotencyKey = idempotencyKey.trim();
        if (idempotencyKey.length() > 100) {
            throw new IllegalArgumentException("La clave de idempotencia excede el límite permitido");
        }
        Optional<Payment> existing = paymentRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            Payment payment = existing.get();
            if (!payment.getOrder().getId().equals(orderId)) {
                throw new DuplicateResourceException("La clave de idempotencia ya está asociada");
            }
            return payment;
        }

        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));
        if (order.getStatus() != CustomerOrder.OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("El pedido no admite un nuevo pago");
        }
        List<Payment> orderPayments = paymentRepository.findByOrder_IdOrderByCreatedAtDesc(orderId);
        if (orderPayments.stream().anyMatch(payment ->
                payment.getStatus() == Payment.PaymentStatus.PENDING
                        || payment.getStatus() == Payment.PaymentStatus.PROCESSING
                        || payment.getStatus() == Payment.PaymentStatus.SUCCEEDED)) {
            throw new PaymentException("El pedido ya tiene un pago activo o exitoso");
        }

        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProvider(Payment.PaymentProvider.CULQI);
        payment.setAmount(order.getTotal());
        payment.setIdempotencyKey(idempotencyKey);
        payment.setStatus(Payment.PaymentStatus.PENDING);
        return paymentRepository.save(payment);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public List<Payment> findByOrder(Long orderId) {
        return paymentRepository.findByOrder_IdOrderByCreatedAtDesc(orderId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public Page<Payment> findByOrder(Long orderId, Pageable pageable) {
        return paymentRepository.findByOrder_IdOrderByCreatedAtDesc(orderId, pageable);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Optional<Payment> findByProviderPaymentId(String providerPaymentId) {
        return paymentRepository.findByProviderPaymentId(providerPaymentId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Optional<Payment> findByIdempotencyKey(String key) {
        return paymentRepository.findByIdempotencyKey(key);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<Payment> findByStatus(Payment.PaymentStatus status, Pageable pageable) {
        return paymentRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<Payment> findWebhookEvents(Pageable pageable) {
        return paymentRepository.findByWebhookEventIdIsNotNullOrderByCreatedAtDesc(pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Payment markProcessing(Long paymentId, String providerPaymentId) {
        Payment payment = getPayment(paymentId);
        if (payment.getStatus() != Payment.PaymentStatus.PENDING) {
            throw new PaymentException("El pago no está pendiente");
        }
        if (providerPaymentId == null || providerPaymentId.isBlank()) {
            throw new IllegalArgumentException("El identificador del proveedor es obligatorio");
        }
        paymentRepository.findByProviderPaymentId(providerPaymentId).ifPresent(existing -> {
            if (!existing.getId().equals(paymentId)) {
                throw new DuplicateResourceException("El identificador de proveedor ya existe");
            }
        });
        payment.setProviderPaymentId(providerPaymentId.trim());
        payment.setStatus(Payment.PaymentStatus.PROCESSING);
        return paymentRepository.save(payment);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Payment markFailed(Long paymentId) {
        Payment payment = getPayment(paymentId);
        if (payment.getStatus() == Payment.PaymentStatus.SUCCEEDED
                || payment.getStatus() == Payment.PaymentStatus.REFUNDED) {
            throw new PaymentException("No se puede rechazar un pago confirmado");
        }
        payment.setStatus(Payment.PaymentStatus.FAILED);
        return paymentRepository.save(payment);
    }

    private Payment getPayment(Long id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pago", id));
    }
}
