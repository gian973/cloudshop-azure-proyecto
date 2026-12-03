package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 120) String slug,
        @Size(max = 500) String description,
        @Size(max = 500) @Pattern(regexp = "https?://.+", message = "Debe ser una URL HTTP o HTTPS")
        String imageUrl,
        @PositiveOrZero Integer displayOrder
) {
}
