package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CouponCreateRequest(
        @NotBlank @Size(max = 50) String code,
        @Size(max = 255) String description,
        @NotNull Coupon.DiscountType discountType,
        @NotNull @DecimalMin("0.01") BigDecimal discountValue,
        @DecimalMin("0.00") BigDecimal minimumPurchase,
        @DecimalMin("0.01") BigDecimal maximumDiscount,
        @NotNull @Positive Integer usageLimit,
        LocalDateTime startsAt,
        @NotNull LocalDateTime expiresAt
) {
}
