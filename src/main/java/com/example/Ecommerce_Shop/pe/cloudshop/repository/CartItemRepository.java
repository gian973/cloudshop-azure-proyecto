package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;

import com.example.Ecommerce_Shop.pe.cloudshop.model.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    @EntityGraph(attributePaths = "product")
    List<CartItem> findByCart_Id(Long cartId);

    @EntityGraph(attributePaths = "product")
    Page<CartItem> findByCart_Id(Long cartId, Pageable pageable);

    Optional<CartItem> findByCart_IdAndProduct_Id(Long cartId, Long productId);

    boolean existsByCart_IdAndProduct_Id(Long cartId, Long productId);

    long deleteByCart_Id(Long cartId);
}
