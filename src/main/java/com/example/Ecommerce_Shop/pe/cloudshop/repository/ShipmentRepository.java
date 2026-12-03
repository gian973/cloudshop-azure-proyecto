package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Shipment;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"order", "order.user"})
    Page<Shipment> findAll(Pageable pageable);

    Optional<Shipment> findByOrder_Id(Long orderId);

    Optional<Shipment> findByTrackingNumber(String trackingNumber);

    List<Shipment> findByStatusOrderByCreatedAtDesc(
            Shipment.ShipmentStatus status
    );

    Page<Shipment> findByStatusOrderByCreatedAtDesc(
            Shipment.ShipmentStatus status,
            Pageable pageable
    );
}
