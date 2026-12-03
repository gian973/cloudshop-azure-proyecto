package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.math.BigDecimal;

public record CouponValidationResponse(
        String code,
        boolean valid,
        BigDecimal discountAmount,
        BigDecimal amountAfterDiscount
) {
}
