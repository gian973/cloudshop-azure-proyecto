package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OrderItemRequest(
        @NotNull @Positive Long productId,
        @NotNull @Positive @Max(100) Integer quantity
) {
}
