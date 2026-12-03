package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Shipment;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ShipmentRepository;

@Service
public class ShipmentService {

    private static final Map<Shipment.ShipmentStatus, Set<Shipment.ShipmentStatus>> TRANSITIONS =
            allowedTransitions();

    private final ShipmentRepository shipmentRepository;
    private final CustomerOrderRepository orderRepository;
    private final NotificationService notifications;

    public ShipmentService(
            ShipmentRepository shipmentRepository,
            CustomerOrderRepository orderRepository, NotificationService notifications
    ) {
        this.shipmentRepository = shipmentRepository;
        this.orderRepository = orderRepository;
        this.notifications = notifications;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Shipment create(
            Long orderId,
            String carrier,
            String trackingNumber,
            String trackingUrl,
            String deliveryAddress,
            LocalDateTime estimatedDelivery
    ) {
        if (shipmentRepository.findByOrder_Id(orderId).isPresent()) {
            throw new DuplicateResourceException("El pedido ya tiene un envío");
        }
        if (trackingNumber == null || trackingNumber.isBlank()) {
            throw new IllegalArgumentException("El número de seguimiento es obligatorio");
        }
        if (shipmentRepository.findByTrackingNumber(trackingNumber).isPresent()) {
            throw new DuplicateResourceException("El número de seguimiento ya está registrado");
        }
        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));
        if (order.getStatus() != CustomerOrder.OrderStatus.PAID
                && order.getStatus() != CustomerOrder.OrderStatus.PROCESSING) {
            throw new BusinessException("Solo se pueden enviar pedidos con pago confirmado");
        }
        Shipment shipment = new Shipment();
        shipment.setOrder(order);
        shipment.setCarrier(carrier);
        shipment.setTrackingNumber(trackingNumber.trim());
        shipment.setTrackingUrl(trackingUrl);
        shipment.setDeliveryAddress(requireText(deliveryAddress, "Dirección de entrega"));
        shipment.setEstimatedDelivery(estimatedDelivery);
        return shipmentRepository.save(shipment);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Shipment update(Long id, String carrier, String trackingNumber, String trackingUrl,
            String deliveryAddress, LocalDateTime estimatedDelivery) {
        Shipment shipment = shipmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Envío", id));
        String tracking = requireText(trackingNumber, "Número de seguimiento");
        shipmentRepository.findByTrackingNumber(tracking).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new DuplicateResourceException("El número de seguimiento ya está registrado");
            }
        });
        shipment.setCarrier(carrier);
        shipment.setTrackingNumber(tracking);
        shipment.setTrackingUrl(trackingUrl);
        shipment.setDeliveryAddress(requireText(deliveryAddress, "Dirección de entrega"));
        shipment.setEstimatedDelivery(estimatedDelivery);
        return shipmentRepository.save(shipment);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public Shipment findByOrder(Long orderId) {
        return shipmentRepository.findByOrder_Id(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Envío del pedido", orderId));
    }

    @Transactional(readOnly = true)
    public Shipment findByTrackingNumber(String trackingNumber) {
        return shipmentRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Envío", trackingNumber));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<Shipment> findByStatus(Shipment.ShipmentStatus status, Pageable pageable) {
        return shipmentRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Shipment changeStatus(Long shipmentId, Shipment.ShipmentStatus newStatus) {
        Shipment shipment = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Envío", shipmentId));
        Set<Shipment.ShipmentStatus> allowed = TRANSITIONS.get(shipment.getStatus());
        if (newStatus == null || allowed == null || !allowed.contains(newStatus)) {
            throw new IllegalArgumentException("La transición de envío no está permitida");
        }
        shipment.setStatus(newStatus);
        if (newStatus == Shipment.ShipmentStatus.SHIPPED) {
            shipment.setShippedAt(LocalDateTime.now());
            notifications.create(shipment.getOrder().getUser().getId(), "Pedido enviado",
                    "Tu envío está en camino. Seguimiento: " + shipment.getTrackingNumber(),
                    com.example.Ecommerce_Shop.pe.cloudshop.model.Notification.NotificationType.ORDER_SHIPPED, shipment.getOrder().getId());
        } else if (newStatus == Shipment.ShipmentStatus.DELIVERED) {
            shipment.setDeliveredAt(LocalDateTime.now());
            notifications.create(shipment.getOrder().getUser().getId(), "Pedido entregado",
                    "Tu pedido fue entregado", com.example.Ecommerce_Shop.pe.cloudshop.model.Notification.NotificationType.ORDER_DELIVERED, shipment.getOrder().getId());
        }
        return shipmentRepository.save(shipment);
    }

    private static Map<Shipment.ShipmentStatus, Set<Shipment.ShipmentStatus>> allowedTransitions() {
        Map<Shipment.ShipmentStatus, Set<Shipment.ShipmentStatus>> transitions =
                new EnumMap<>(Shipment.ShipmentStatus.class);
        transitions.put(Shipment.ShipmentStatus.PREPARING, EnumSet.of(
                Shipment.ShipmentStatus.READY_TO_SHIP,
                Shipment.ShipmentStatus.CANCELLED
        ));
        transitions.put(Shipment.ShipmentStatus.READY_TO_SHIP, EnumSet.of(
                Shipment.ShipmentStatus.SHIPPED,
                Shipment.ShipmentStatus.CANCELLED
        ));
        transitions.put(Shipment.ShipmentStatus.SHIPPED, EnumSet.of(
                Shipment.ShipmentStatus.IN_TRANSIT,
                Shipment.ShipmentStatus.DELIVERY_FAILED,
                Shipment.ShipmentStatus.RETURNED
        ));
        transitions.put(Shipment.ShipmentStatus.IN_TRANSIT, EnumSet.of(
                Shipment.ShipmentStatus.OUT_FOR_DELIVERY,
                Shipment.ShipmentStatus.DELIVERY_FAILED,
                Shipment.ShipmentStatus.RETURNED
        ));
        transitions.put(Shipment.ShipmentStatus.OUT_FOR_DELIVERY, EnumSet.of(
                Shipment.ShipmentStatus.DELIVERED,
                Shipment.ShipmentStatus.DELIVERY_FAILED,
                Shipment.ShipmentStatus.RETURNED
        ));
        transitions.put(Shipment.ShipmentStatus.DELIVERY_FAILED, EnumSet.of(
                Shipment.ShipmentStatus.IN_TRANSIT,
                Shipment.ShipmentStatus.RETURNED
        ));
        return Map.copyOf(transitions);
    }

    private String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " es obligatorio");
        }
        return value.trim();
    }
}
