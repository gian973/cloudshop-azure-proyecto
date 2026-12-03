package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Review;

public record ReviewResponse(
        Long id,
        Long userId,
        String userName,
        Long productId,
        Integer rating,
        String comment,
        boolean verifiedPurchase,
        boolean approved,
        LocalDateTime createdAt
) {
    public static ReviewResponse from(Review review) {
        return new ReviewResponse(
                review.getId(),
                review.getUser().getId(),
                review.getUser().getFullName(),
                review.getProduct().getId(),
                review.getRating(),
                review.getComment(),
                review.isVerifiedPurchase(),
                review.isApproved(),
                review.getCreatedAt()
        );
    }
}
