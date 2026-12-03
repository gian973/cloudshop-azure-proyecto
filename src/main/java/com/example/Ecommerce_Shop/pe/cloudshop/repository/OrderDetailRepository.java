package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Ecommerce_Shop.pe.cloudshop.model.OrderDetail;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;

public interface OrderDetailRepository extends JpaRepository<OrderDetail, Long> {

    @EntityGraph(attributePaths = "product")
    List<OrderDetail> findByOrder_Id(Long orderId);

    @EntityGraph(attributePaths = "product")
    Page<OrderDetail> findByOrder_Id(Long orderId, Pageable pageable);

    boolean existsByOrder_User_IdAndProduct_IdAndOrder_Status(
            Long userId,
            Long productId,
            CustomerOrder.OrderStatus status
    );

    @Query("""
        SELECT d.product
        FROM OrderDetail d
        WHERE d.order.id = :orderId
    """)
    List<Product> findProductsByOrderId(@Param("orderId") Long orderId);

    @Query(
        value = """
            SELECT d.product
            FROM OrderDetail d
            WHERE d.order.id = :orderId
        """,
        countQuery = """
            SELECT COUNT(d)
            FROM OrderDetail d
            WHERE d.order.id = :orderId
        """
    )
    Page<Product> findProductsByOrderId(
            @Param("orderId") Long orderId,
            Pageable pageable
    );
}
