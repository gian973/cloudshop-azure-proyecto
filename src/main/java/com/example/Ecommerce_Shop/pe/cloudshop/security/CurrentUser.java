package com.example.Ecommerce_Shop.pe.cloudshop.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public User require(Authentication authentication) {
        return users.findByEmailAndEnabledTrue(authentication.getName())
                .orElseThrow(() -> new UsernameNotFoundException("La cuenta ya no está disponible"));
    }
}
