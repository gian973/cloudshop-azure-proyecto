package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import java.time.LocalDateTime;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Address;

public record AddressResponse(
        Long id,
        Long userId,
        String alias,
        String street,
        String district,
        String city,
        String department,
        String postalCode,
        String reference,
        boolean defaultAddress,
        boolean active,
        LocalDateTime createdAt
) {
    public static AddressResponse from(Address address) {
        return new AddressResponse(
                address.getId(),
                address.getUser().getId(),
                address.getAlias(),
                address.getStreet(),
                address.getDistrict(),
                address.getCity(),
                address.getDepartment(),
                address.getPostalCode(),
                address.getReference(),
                address.isDefaultAddress(),
                address.isActive(),
                address.getCreatedAt()
        );
    }
}
