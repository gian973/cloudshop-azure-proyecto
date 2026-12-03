package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime start, LocalDateTime end);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user")
    Page<CustomerOrder> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            LocalDateTime start, LocalDateTime end, Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user")
    Page<CustomerOrder> findAll(Pageable pageable);

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user")
    Optional<CustomerOrder> findById(Long id);

    Optional<CustomerOrder> findByOrderNumber(String orderNumber);

    Optional<CustomerOrder> findByCheckoutToken(String checkoutToken);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM CustomerOrder o WHERE o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") Long id);

    boolean existsByOrderNumber(String orderNumber);

    List<CustomerOrder> findByUser_IdOrderByCreatedAtDesc(Long userId);

    Page<CustomerOrder> findByUser_IdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    List<CustomerOrder> findByStatusOrderByCreatedAtDesc(
            CustomerOrder.OrderStatus status
    );

    Page<CustomerOrder> findByStatusOrderByCreatedAtDesc(
            CustomerOrder.OrderStatus status,
            Pageable pageable
    );

    long countByStatus(CustomerOrder.OrderStatus status);

    @Query("""
        SELECT COALESCE(SUM(o.total), 0)
        FROM CustomerOrder o
        WHERE o.status = :status
    """)
    BigDecimal sumTotalByStatus(
            @Param("status") CustomerOrder.OrderStatus status
    );
}
