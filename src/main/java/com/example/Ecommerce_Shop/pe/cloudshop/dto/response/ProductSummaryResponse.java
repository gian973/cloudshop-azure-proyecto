package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;

public record ProductSummaryResponse(
        Long id,
        Long categoryId,
        String name,
        String sku,
        BigDecimal price,
        String imageUrl
) {
    public static ProductSummaryResponse from(Product product) {
        return new ProductSummaryResponse(
                product.getId(),
                product.getCategory().getId(),
                product.getName(),
                product.getSku(),
                product.getPrice(),
                product.getImageUrl()
        );
    }
}
