package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Wishlist;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.WishlistRepository;

@Service
public class WishlistService {

    private final WishlistRepository wishlistRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public WishlistService(
            WishlistRepository wishlistRepository,
            UserRepository userRepository,
            ProductRepository productRepository
    ) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Wishlist getOrCreate(Long userId) {
        return wishlistRepository.findByUser_Id(userId).orElseGet(() -> {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario", userId));
            Wishlist wishlist = new Wishlist();
            wishlist.setUser(user);
            return wishlistRepository.save(wishlist);
        });
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Wishlist addProduct(Long userId, Long productId) {
        Wishlist wishlist = getOrCreate(userId);
        if (!wishlistRepository.existsByUser_IdAndProducts_Id(userId, productId)) {
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Producto", productId));
            if (!product.isActive()) {
                throw new IllegalArgumentException("No se puede guardar un producto inactivo");
            }
            wishlist.addProduct(product);
        }
        return wishlistRepository.save(wishlist);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Wishlist removeProduct(Long userId, Long productId) {
        Wishlist wishlist = wishlistRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Lista de deseos", userId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto", productId));
        wishlist.removeProduct(product);
        return wishlistRepository.save(wishlist);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public List<Product> findProducts(Long userId) {
        return wishlistRepository.findProductsByUserId(userId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Page<Product> findProducts(Long userId, Pageable pageable) {
        return wishlistRepository.findProductsByUserId(userId, pageable);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public boolean contains(Long userId, Long productId) {
        return wishlistRepository.existsByUser_IdAndProducts_Id(userId, productId);
    }
}
