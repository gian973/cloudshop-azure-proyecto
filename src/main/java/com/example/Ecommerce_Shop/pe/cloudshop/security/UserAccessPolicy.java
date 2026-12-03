package com.example.Ecommerce_Shop.pe.cloudshop.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Component("userAccessPolicy")
public class UserAccessPolicy {

    private final UserRepository userRepository;
    private final CustomerOrderRepository orderRepository;

    public UserAccessPolicy(
            UserRepository userRepository,
            CustomerOrderRepository orderRepository
    ) {
        this.userRepository = userRepository;
        this.orderRepository = orderRepository;
    }

    @Transactional(readOnly = true)
    public boolean isOwner(Long userId) {
        Authentication authentication = currentAuthentication();
        return authentication != null && userRepository.findById(userId)
                .map(user -> user.isEnabled()
                        && user.getEmail().equalsIgnoreCase(authentication.getName()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean isCurrentEmail(String email) {
        Authentication authentication = currentAuthentication();
        return authentication != null && email != null
                && email.equalsIgnoreCase(authentication.getName());
    }

    @Transactional(readOnly = true)
    public boolean ownsOrder(Long orderId) {
        Authentication authentication = currentAuthentication();
        return authentication != null && orderRepository.findById(orderId)
                .map(order -> order.getUser().isEnabled()
                        && order.getUser().getEmail().equalsIgnoreCase(authentication.getName()))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean ownsOrderNumber(String orderNumber) {
        Authentication authentication = currentAuthentication();
        return authentication != null && orderRepository.findByOrderNumber(orderNumber)
                .map(order -> order.getUser().isEnabled()
                        && order.getUser().getEmail().equalsIgnoreCase(authentication.getName()))
                .orElse(false);
    }

    private Authentication currentAuthentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getPrincipal())) {
            return null;
        }
        return authentication;
    }
}
