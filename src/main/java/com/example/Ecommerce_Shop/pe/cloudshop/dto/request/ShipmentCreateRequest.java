package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ShipmentCreateRequest(
        @NotNull @Positive Long orderId,
        @Size(max = 100) String carrier,
        @NotBlank @Size(max = 100) String trackingNumber,
        @Size(max = 500) @Pattern(regexp = "https?://.+", message = "Debe ser una URL HTTP o HTTPS")
        String trackingUrl,
        @NotBlank @Size(max = 500) String deliveryAddress,
        LocalDateTime estimatedDelivery
) {
}
