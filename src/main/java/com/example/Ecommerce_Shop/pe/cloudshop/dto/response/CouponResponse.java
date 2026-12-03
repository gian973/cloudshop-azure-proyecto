package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;

public record CouponResponse(
        Long id,
        String code,
        String description,
        Coupon.DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minimumPurchase,
        BigDecimal maximumDiscount,
        Integer usageLimit,
        Integer usageCount,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        boolean active
) {
    public static CouponResponse from(Coupon coupon) {
        return new CouponResponse(
                coupon.getId(),
                coupon.getCode(),
                coupon.getDescription(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMinimumPurchase(),
                coupon.getMaximumDiscount(),
                coupon.getUsageLimit(),
                coupon.getUsageCount(),
                coupon.getStartsAt(),
                coupon.getExpiresAt(),
                coupon.isActive()
        );
    }
}
