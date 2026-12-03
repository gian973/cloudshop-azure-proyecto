package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;

import com.example.Ecommerce_Shop.pe.cloudshop.model.CartItem;

public record CartItemResponse(
        Long id,
        Long productId,
        String productName,
        String sku,
        String imageUrl,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal subtotal
) {
    public static CartItemResponse from(CartItem item) {
        BigDecimal subtotal = item.getProduct().getPrice()
                .multiply(BigDecimal.valueOf(item.getQuantity()));
        return new CartItemResponse(
                item.getId(),
                item.getProduct().getId(),
                item.getProduct().getName(),
                item.getProduct().getSku(),
                item.getProduct().getImageUrl(),
                item.getProduct().getPrice(),
                item.getQuantity(),
                subtotal
        );
    }
}
