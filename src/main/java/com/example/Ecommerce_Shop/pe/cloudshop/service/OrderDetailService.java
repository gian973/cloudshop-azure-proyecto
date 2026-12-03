package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.math.BigDecimal;
import java.util.List;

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
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.OrderDetailRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;

@Service
public class OrderDetailService {

    private final OrderDetailRepository orderDetailRepository;
    private final CustomerOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public OrderDetailService(
            OrderDetailRepository orderDetailRepository,
            CustomerOrderRepository orderRepository,
            ProductRepository productRepository,
            ProductService productService
    ) {
        this.orderDetailRepository = orderDetailRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public OrderDetail addProduct(Long orderId, Long productId, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser positiva");
        }
        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Pedido", orderId));
        if (order.getStatus() != CustomerOrder.OrderStatus.PENDING_PAYMENT) {
            throw new BusinessException("No se pueden editar los detalles de este pedido");
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto", productId));
        productService.reserveStock(product, quantity);

        BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(quantity));
        OrderDetail detail = new OrderDetail();
        detail.setOrder(order);
        detail.setProduct(product);
        detail.setQuantity(quantity);
        detail.setUnitPrice(product.getPrice());
        detail.setSubtotal(subtotal);
        order.setTotal(order.getTotal().add(subtotal));
        orderRepository.save(order);
        return orderDetailRepository.save(detail);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public List<OrderDetail> findByOrder(Long orderId) {
        return orderDetailRepository.findByOrder_Id(orderId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public Page<OrderDetail> findByOrder(Long orderId, Pageable pageable) {
        return orderDetailRepository.findByOrder_Id(orderId, pageable);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.ownsOrder(#orderId)")
    public List<Product> findProductsByOrder(Long orderId) {
        return orderDetailRepository.findProductsByOrderId(orderId);
    }
}
