package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;

public record CustomerOrderResponse(
        Long id,
        Long userId,
        String orderNumber,
        BigDecimal total,
        String deliveryAddress,
        String couponCode,
        BigDecimal discountAmount,
        CustomerOrder.OrderStatus status,
        LocalDateTime createdAt,
        List<OrderDetailResponse> details
) {
    public static CustomerOrderResponse from(CustomerOrder order) {
        return new CustomerOrderResponse(
                order.getId(),
                order.getUser().getId(),
                order.getOrderNumber(),
                order.getTotal(),
                order.getDeliveryAddress(),
                order.getCouponCode(),
                order.getDiscountAmount(),
                order.getStatus(),
                order.getCreatedAt(),
                order.getDetails().stream().map(OrderDetailResponse::from).toList()
        );
    }
}
