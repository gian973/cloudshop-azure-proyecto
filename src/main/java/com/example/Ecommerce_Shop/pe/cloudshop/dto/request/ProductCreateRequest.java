package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProductCreateRequest(
        @NotNull @Positive Long categoryId,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 65535) String description,
        @NotBlank @Size(max = 50) String sku,
        @NotNull @Positive BigDecimal price,
        @NotNull @PositiveOrZero Integer stock,
        @Size(max = 500) @Pattern(regexp = "https?://.+", message = "Debe ser una URL HTTP o HTTPS")
        String imageUrl
) {
}
