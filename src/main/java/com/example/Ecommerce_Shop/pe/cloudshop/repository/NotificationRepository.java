package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "user")
    Page<Notification> findAll(Pageable pageable);

    List<Notification> findByUser_IdOrderByCreatedAtDesc(Long userId);

    Page<Notification> findByUser_IdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    List<Notification> findByUser_IdAndReadFalseOrderByCreatedAtDesc(Long userId);

    Page<Notification> findByUser_IdAndReadFalseOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    long countByUser_IdAndReadFalse(Long userId);
}
