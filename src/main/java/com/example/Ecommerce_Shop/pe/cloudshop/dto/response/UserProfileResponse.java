package com.example.Ecommerce_Shop.pe.cloudshop.dto.response;

import com.example.Ecommerce_Shop.pe.cloudshop.model.User;

public record UserProfileResponse(
        Long id,
        String fullName,
        String email
) {
    public static UserProfileResponse from(User user) {
        return new UserProfileResponse(user.getId(), user.getFullName(), user.getEmail());
    }
}
