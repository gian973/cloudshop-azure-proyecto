package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;

import com.example.Ecommerce_Shop.pe.cloudshop.model.OrderDetail;

public record OrderDetailResponse(
        Long id,
        Long productId,
        String productName,
        String sku,
        Integer quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal
) {
    public static OrderDetailResponse from(OrderDetail detail) {
        return new OrderDetailResponse(
                detail.getId(),
                detail.getProduct().getId(),
                detail.getProduct().getName(),
                detail.getProduct().getSku(),
                detail.getQuantity(),
                detail.getUnitPrice(),
                detail.getSubtotal()
        );
    }
}
