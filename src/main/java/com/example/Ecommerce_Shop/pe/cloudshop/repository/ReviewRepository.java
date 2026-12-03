package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Review;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "product"})
    Page<Review> findAll(Pageable pageable);

    List<Review> findByProduct_IdOrderByCreatedAtDesc(Long productId);

    Page<Review> findByProduct_IdOrderByCreatedAtDesc(
            Long productId,
            Pageable pageable
    );

    List<Review> findByProduct_IdAndApprovedTrueAndActiveTrueOrderByCreatedAtDesc(
            Long productId
    );

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "product"})
    Page<Review> findByProduct_IdAndApprovedTrueAndActiveTrueOrderByCreatedAtDesc(
            Long productId,
            Pageable pageable
    );

    Optional<Review> findByUser_IdAndProduct_Id(Long userId, Long productId);

    boolean existsByUser_IdAndProduct_Id(Long userId, Long productId);

    @Query("""
        SELECT AVG(r.rating)
        FROM Review r
        WHERE r.product.id = :productId
        AND r.approved = true
        AND r.active = true
    """)
    Optional<Double> findAverageRatingByProductId(
            @Param("productId") Long productId
    );
}
