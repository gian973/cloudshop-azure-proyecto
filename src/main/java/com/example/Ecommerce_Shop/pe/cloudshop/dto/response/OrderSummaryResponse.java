package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;

public record OrderSummaryResponse(
        Long id,
        String orderNumber,
        BigDecimal total,
        CustomerOrder.OrderStatus status,
        LocalDateTime createdAt
) {
    public static OrderSummaryResponse from(CustomerOrder order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getTotal(),
                order.getStatus(),
                order.getCreatedAt()
        );
    }
}
