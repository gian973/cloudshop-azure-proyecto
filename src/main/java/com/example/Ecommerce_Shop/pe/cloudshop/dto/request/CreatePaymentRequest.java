package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(
        @NotNull @Positive Long orderId,
        @NotBlank @Size(max = 100) String idempotencyKey
) {
}
