package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.time.LocalDateTime;
import java.util.List;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Wishlist;

public record WishlistResponse(
        Long id,
        Long userId,
        List<WishlistItemResponse> items,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static WishlistResponse from(Wishlist wishlist) {
        return new WishlistResponse(
                wishlist.getId(),
                wishlist.getUser().getId(),
                wishlist.getProducts().stream().map(WishlistItemResponse::from).toList(),
                wishlist.getCreatedAt(),
                wishlist.getUpdatedAt()
        );
    }
}
