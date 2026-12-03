package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;

public record AddCartItemRequest(
        @NotNull @Positive Long productId,
        @NotNull @Positive @Max(100) Integer quantity
) {
}
