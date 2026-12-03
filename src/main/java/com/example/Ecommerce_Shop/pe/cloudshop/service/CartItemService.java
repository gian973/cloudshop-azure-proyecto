package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.InsufficientStockException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Cart;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CartItem;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CartItemRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CartRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;

@Service
public class CartItemService {

    private final CartItemRepository cartItemRepository;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;

    public CartItemService(
            CartItemRepository cartItemRepository,
            CartRepository cartRepository,
            ProductRepository productRepository
    ) {
        this.cartItemRepository = cartItemRepository;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public CartItem addProduct(Long userId, Long productId, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser positiva");
        }
        Cart cart = getCart(userId);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto", productId));
        if (!product.isActive() || !product.getCategory().isActive() || product.getStock() < quantity) {
            throw new InsufficientStockException(product.getName());
        }

        CartItem existing = cartItemRepository.findByCart_IdAndProduct_Id(cart.getId(), productId)
                .orElse(null);
        int newQuantity = existing == null
                ? quantity
                : Math.addExact(existing.getQuantity(), quantity);
        if (newQuantity > 100) {
            throw new IllegalArgumentException("La cantidad máxima por producto es 100");
        }
        if (product.getStock() < newQuantity) {
            throw new InsufficientStockException(product.getName());
        }
        if (existing != null) {
            existing.setQuantity(newQuantity);
            return cartItemRepository.save(existing);
        }
        CartItem item = new CartItem();
        item.setCart(cart);
        item.setProduct(product);
        item.setQuantity(quantity);
        return cartItemRepository.save(item);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public CartItem updateQuantity(Long userId, Long itemId, int quantity) {
        if (quantity < 1 || quantity > 100) {
            throw new IllegalArgumentException("La cantidad debe ser positiva");
        }
        CartItem item = getOwnedItem(userId, itemId);
        if (!item.getProduct().isActive() || !item.getProduct().getCategory().isActive() || item.getProduct().getStock() < quantity) {
            throw new InsufficientStockException(item.getProduct().getName());
        }
        item.setQuantity(quantity);
        return cartItemRepository.save(item);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public void remove(Long userId, Long itemId) {
        CartItem item = getOwnedItem(userId, itemId);
        Cart cart = item.getCart();
        cart.removeItem(item);
        cartRepository.save(cart);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public List<CartItem> findByUser(Long userId) {
        return cartItemRepository.findByCart_Id(getCart(userId).getId());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Page<CartItem> findByUser(Long userId, Pageable pageable) {
        return cartItemRepository.findByCart_Id(getCart(userId).getId(), pageable);
    }

    private Cart getCart(Long userId) {
        return cartRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Carrito", userId));
    }

    private CartItem getOwnedItem(Long userId, Long itemId) {
        CartItem item = cartItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Artículo del carrito", itemId));
        if (!item.getCart().getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Artículo del carrito", itemId);
        }
        return item;
    }
}
