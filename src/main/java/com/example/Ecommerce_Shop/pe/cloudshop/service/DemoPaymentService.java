package com.example.Ecommerce_Shop.pe.cloudshop.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.PaymentException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Payment;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.PaymentRepository;

@Service
public class DemoPaymentService {

    private final CustomerOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final boolean enabled;
    private final NotificationService notifications;

    public DemoPaymentService(CustomerOrderRepository orderRepository, PaymentRepository paymentRepository,
            @Value("${app.demo-payment.enabled:false}") boolean enabled, NotificationService notifications) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.enabled = enabled;
        this.notifications = notifications;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public Payment confirm(Long orderId) {
        if (!enabled) {
            throw new BusinessException("El pago de demostración está deshabilitado");
        }
        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));
        Payment previous = paymentRepository.findByIdempotencyKey("demo-order-" + orderId).orElse(null);
        if (order.getStatus() == CustomerOrder.OrderStatus.PAID) {
            if (previous != null && previous.getStatus() == Payment.PaymentStatus.SUCCEEDED) {
                return previous;
            }
            throw new PaymentException("El pedido ya fue pagado por otro medio");
        }
        if (order.getStatus() != CustomerOrder.OrderStatus.PENDING_PAYMENT) {
            throw new PaymentException("El pedido no admite un pago");
        }
        if (previous != null) {
            throw new PaymentException("El intento de pago anterior no está confirmado");
        }
        if (!paymentRepository.findByOrder_IdOrderByCreatedAtDesc(orderId).isEmpty()) {
            throw new PaymentException("El pedido ya tiene un intento de pago");
        }
        Payment payment = new Payment();
        payment.setOrder(order);
        payment.setProvider(Payment.PaymentProvider.DEMO);
        payment.setAmount(order.getTotal());
        payment.setIdempotencyKey("demo-order-" + orderId);
        payment.setStatus(Payment.PaymentStatus.SUCCEEDED);
        payment = paymentRepository.save(payment);
        order.setStatus(CustomerOrder.OrderStatus.PAID);
        orderRepository.save(order);
        notifications.create(order.getUser().getId(), "Pago confirmado", "Confirmamos el pago de " + order.getOrderNumber(),
                com.example.Ecommerce_Shop.pe.cloudshop.model.Notification.NotificationType.PAYMENT_SUCCESS, orderId);
        return payment;
    }
}
