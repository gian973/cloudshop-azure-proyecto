package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Shipment;

public record ShipmentResponse(
        Long id,
        Long orderId,
        String orderNumber,
        String carrier,
        String trackingNumber,
        String trackingUrl,
        Shipment.ShipmentStatus status,
        String deliveryAddress,
        LocalDateTime estimatedDelivery,
        LocalDateTime shippedAt,
        LocalDateTime deliveredAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ShipmentResponse from(Shipment shipment) {
        return new ShipmentResponse(
                shipment.getId(),
                shipment.getOrder().getId(),
                shipment.getOrder().getOrderNumber(),
                shipment.getCarrier(),
                shipment.getTrackingNumber(),
                shipment.getTrackingUrl(),
                shipment.getStatus(),
                shipment.getDeliveryAddress(),
                shipment.getEstimatedDelivery(),
                shipment.getShippedAt(),
                shipment.getDeliveredAt(),
                shipment.getCreatedAt(),
                shipment.getUpdatedAt()
        );
    }
}
