package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Wishlist;

public interface WishlistRepository extends JpaRepository<Wishlist, Long> {

    Optional<Wishlist> findByUser_Id(Long userId);

    @Query("""
        SELECT p
        FROM Wishlist w
        JOIN w.products p
        WHERE w.user.id = :userId
    """)
    List<Product> findProductsByUserId(@Param("userId") Long userId);

    @Query(
        value = """
            SELECT p
            FROM Wishlist w
            JOIN w.products p
            WHERE w.user.id = :userId
        """,
        countQuery = """
            SELECT COUNT(p)
            FROM Wishlist w
            JOIN w.products p
            WHERE w.user.id = :userId
        """
    )
    Page<Product> findProductsByUserId(
            @Param("userId") Long userId,
            Pageable pageable
    );

    boolean existsByUser_IdAndProducts_Id(Long userId, Long productId);
}
