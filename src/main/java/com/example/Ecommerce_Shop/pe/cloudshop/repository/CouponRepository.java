package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;

public interface CouponRepository extends JpaRepository<Coupon, Long> {

    Optional<Coupon> findByCode(String code);

    boolean existsByCode(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Coupon c WHERE c.code = :code")
    Optional<Coupon> findByCodeForUpdate(@Param("code") String code);

    List<Coupon> findByActiveTrueAndStartsAtLessThanEqualAndExpiresAtGreaterThanEqual(
            LocalDateTime now,
            LocalDateTime currentTime
    );

    Page<Coupon> findByActiveTrueAndStartsAtLessThanEqualAndExpiresAtGreaterThanEqual(
            LocalDateTime now,
            LocalDateTime currentTime,
            Pageable pageable
    );

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.active = true
        AND c.startsAt <= :now
        AND c.expiresAt >= :now
        AND c.usageCount < c.usageLimit
    """)
    List<Coupon> findUsableAt(@Param("now") LocalDateTime now);

    @Query("""
        SELECT c
        FROM Coupon c
        WHERE c.active = true
        AND c.startsAt <= :now
        AND c.expiresAt >= :now
        AND c.usageCount < c.usageLimit
    """)
    Page<Coupon> findUsableAt(
            @Param("now") LocalDateTime now,
            Pageable pageable
    );
}
