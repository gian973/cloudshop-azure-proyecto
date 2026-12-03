package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record WishlistProductRequest(
        @NotNull @Positive Long productId
) {
}
