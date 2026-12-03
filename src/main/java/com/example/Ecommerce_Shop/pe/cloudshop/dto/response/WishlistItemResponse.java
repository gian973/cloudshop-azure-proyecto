package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;

public record WishlistItemResponse(
        Long productId,
        String name,
        String sku,
        String imageUrl
) {
    public static WishlistItemResponse from(Product product) {
        return new WishlistItemResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getImageUrl()
        );
    }
}
