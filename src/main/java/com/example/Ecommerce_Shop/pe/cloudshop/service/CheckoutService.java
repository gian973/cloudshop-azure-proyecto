package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;
import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Address;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Cart;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CartRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;

@Service
public class CheckoutService {

    private final CartRepository cartRepository;
    private final CustomerOrderRepository orderRepository;
    private final AddressService addressService;
    private final CustomerOrderService orderService;
    private final CouponService coupons;
    private final NotificationService notifications;

    public CheckoutService(CartRepository cartRepository, CustomerOrderRepository orderRepository,
            AddressService addressService, CustomerOrderService orderService,
            CouponService coupons, NotificationService notifications) {
        this.cartRepository = cartRepository;
        this.orderRepository = orderRepository;
        this.addressService = addressService;
        this.orderService = orderService;
        this.coupons = coupons;
        this.notifications = notifications;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public CustomerOrder placeOrder(Long userId, Long addressId, String checkoutToken) {
        return placeOrder(userId, addressId, checkoutToken, null);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public CustomerOrder placeOrder(Long userId, Long addressId, String checkoutToken, String couponCode) {
        try {
            UUID.fromString(checkoutToken);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("La solicitud de compra no es válida");
        }
        CustomerOrder previous = orderRepository.findByCheckoutToken(checkoutToken).orElse(null);
        if (previous != null) {
            return requireOwner(previous, userId);
        }
        Cart cart = cartRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Carrito", userId));
        previous = orderRepository.findByCheckoutToken(checkoutToken).orElse(null);
        if (previous != null) {
            return requireOwner(previous, userId);
        }
        Address address = addressService.findByUser(userId).stream()
                .filter(item -> item.getId().equals(addressId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Dirección", addressId));
        List<CustomerOrderService.OrderLine> lines = cart.getItems().stream()
                .map(item -> new CustomerOrderService.OrderLine(
                        item.getProduct().getId(), item.getQuantity()))
                .toList();
        if (lines.isEmpty()) {
            throw new BusinessException("El carrito está vacío");
        }
        CustomerOrder order = orderService.createOrder(userId, lines);
        if (couponCode != null && !couponCode.isBlank()) {
            // Hold the coupon lock through validation, calculation and order persistence.
            var coupon = coupons.recordUsage(couponCode, order.getTotal());
            var discount = coupons.discountFor(coupon, order.getTotal());
            order.setCouponCode(coupon.getCode());
            order.setDiscountAmount(discount);
            order.setTotal(order.getTotal().subtract(discount));
        }
        order.setCheckoutToken(checkoutToken);
        order.setDeliveryAddress(String.join(", ", address.getStreet(), address.getDistrict(),
                address.getCity(), address.getDepartment()));
        orderRepository.save(order);
        cart.clearItems();
        cartRepository.save(cart);
        notifications.create(userId, "Pedido registrado", "Registramos tu pedido " + order.getOrderNumber(),
                com.example.Ecommerce_Shop.pe.cloudshop.model.Notification.NotificationType.ORDER_CREATED, order.getId());
        return order;
    }

    private CustomerOrder requireOwner(CustomerOrder order, Long userId) {
        if (!order.getUser().getId().equals(userId)) {
            throw new DuplicateResourceException("La solicitud de compra ya fue usada");
        }
        return order;
    }
}
