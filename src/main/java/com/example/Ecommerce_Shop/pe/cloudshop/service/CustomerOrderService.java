package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.OrderDetail;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Service
public class CustomerOrderService {

    private final CustomerOrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public CustomerOrderService(
            CustomerOrderRepository orderRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            ProductService productService
    ) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public CustomerOrder createOrder(Long userId, List<OrderLine> requestedLines) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", userId));
        if (!user.isEnabled()) {
            throw new BusinessException("La cuenta de usuario está deshabilitada");
        }
        if (requestedLines == null || requestedLines.isEmpty()) {
            throw new IllegalArgumentException("El pedido debe incluir productos");
        }

        Map<Long, Integer> quantitiesByProduct = new LinkedHashMap<>();
        for (OrderLine line : requestedLines) {
            if (line == null || line.productId() == null || line.quantity() < 1) {
                throw new IllegalArgumentException("Cada detalle debe tener producto y cantidad válidos");
            }
            quantitiesByProduct.merge(line.productId(), line.quantity(), Math::addExact);
        }

        CustomerOrder order = new CustomerOrder();
        order.setUser(user);
        order.setOrderNumber("CS-" + java.util.UUID.randomUUID());
        order.setStatus(CustomerOrder.OrderStatus.PENDING_PAYMENT);
        BigDecimal total = BigDecimal.ZERO;

        for (Map.Entry<Long, Integer> entry : quantitiesByProduct.entrySet()) {
            Product product = productRepository.findById(entry.getKey())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto", entry.getKey()));
            productService.reserveStock(product, entry.getValue());
            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(entry.getValue()));
            OrderDetail detail = new OrderDetail();
            detail.setProduct(product);
            detail.setQuantity(entry.getValue());
            detail.setUnitPrice(product.getPrice());
            detail.setSubtotal(subtotal);
            order.addDetail(detail);
            total = total.add(subtotal);
        }

        order.setTotal(total);
        return orderRepository.save(order);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#id)")
    public CustomerOrder findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", id));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrderNumber(#orderNumber)")
    public CustomerOrder findByOrderNumber(String orderNumber) {
        return orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderNumber));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Page<CustomerOrder> history(Long userId, Pageable pageable) {
        return orderRepository.findByUser_IdOrderByCreatedAtDesc(userId, pageable);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public Page<CustomerOrder> findByStatus(
            CustomerOrder.OrderStatus status,
            Pageable pageable
    ) {
        return orderRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public long countByStatus(CustomerOrder.OrderStatus status) {
        return orderRepository.countByStatus(status);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public BigDecimal totalByStatus(CustomerOrder.OrderStatus status) {
        return orderRepository.sumTotalByStatus(status);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public CustomerOrder changeStatus(Long orderId, CustomerOrder.OrderStatus newStatus) {
        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));
        if (order.getStatus() != CustomerOrder.OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("Este estado solo puede cambiarse mediante el flujo de pago");
        }
        if (!isAllowedTransition(order.getStatus(), newStatus)) {
            throw new BusinessException("Transición de estado de pedido no permitida");
        }
        order.getDetails().forEach(detail ->
                productService.adjustStock(detail.getProduct().getId(), detail.getQuantity()));
        order.setStatus(newStatus);
        return orderRepository.save(order);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public CustomerOrder cancel(Long orderId) {
        CustomerOrder order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));
        if (order.getStatus() == CustomerOrder.OrderStatus.CANCELLED) {
            return order;
        }
        if (order.getStatus() != CustomerOrder.OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("Solo puedes cancelar un pedido pendiente de pago");
        }
        order.getDetails().forEach(detail -> {
            Product product = detail.getProduct();
            product.setStock(Math.addExact(product.getStock(), detail.getQuantity()));
            productRepository.save(product);
        });
        order.setStatus(CustomerOrder.OrderStatus.CANCELLED);
        return orderRepository.save(order);
    }

    private boolean isAllowedTransition(
            CustomerOrder.OrderStatus current,
            CustomerOrder.OrderStatus next
    ) {
        if (current == null || next == null || current == next) {
            return false;
        }
        return current == CustomerOrder.OrderStatus.PENDING_PAYMENT
                && (next == CustomerOrder.OrderStatus.REJECTED
                    || next == CustomerOrder.OrderStatus.EXPIRED
                    || next == CustomerOrder.OrderStatus.CANCELLED);
    }

    public record OrderLine(Long productId, int quantity) {
    }
}
