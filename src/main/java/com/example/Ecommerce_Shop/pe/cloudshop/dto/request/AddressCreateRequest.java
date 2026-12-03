package com.example.Ecommerce_Shop.pe.cloudshop.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddressCreateRequest(
        @NotBlank @Size(max = 50) String alias,
        @NotBlank @Size(max = 150) String street,
        @NotBlank @Size(max = 100) String district,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String department,
        @Size(max = 10) String postalCode,
        @Size(max = 200) String reference,
        boolean makeDefault
) {
}
