package com.example.Ecommerce_Shop.pe.cloudshop.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

class UserAccessPolicyTests {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void onlyOwnerMayAccessOwnResources() {
        UserRepository userRepository = org.mockito.Mockito.mock(UserRepository.class);
        CustomerOrderRepository orderRepository =
                org.mockito.Mockito.mock(CustomerOrderRepository.class);

        User owner = new User();
        owner.setEmail("owner@example.com");
        when(userRepository.findById(7L)).thenReturn(Optional.of(owner));

        CustomerOrder order = new CustomerOrder();
        order.setUser(owner);
        when(orderRepository.findById(15L)).thenReturn(Optional.of(order));

        UserAccessPolicy policy = new UserAccessPolicy(userRepository, orderRepository);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "owner@example.com",
                        "not-used",
                        java.util.List.of()
                )
        );
        assertTrue(policy.isOwner(7L));
        assertTrue(policy.ownsOrder(15L));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "other@example.com",
                        "not-used",
                        java.util.List.of()
                )
        );
        assertFalse(policy.isOwner(7L));
        assertFalse(policy.ownsOrder(15L));
    }
}
