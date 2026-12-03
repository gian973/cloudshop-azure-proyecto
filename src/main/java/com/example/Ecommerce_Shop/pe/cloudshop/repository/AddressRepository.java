package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Address;

public interface AddressRepository extends JpaRepository<Address, Long> {

    List<Address> findByUser_IdOrderByCreatedAtDesc(Long userId);

    Page<Address> findByUser_IdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    Optional<Address> findByUser_IdAndDefaultAddressTrueAndActiveTrue(Long userId);

    List<Address> findByUser_IdAndActiveTrueOrderByDefaultAddressDescCreatedAtDesc(
            Long userId
    );

    Page<Address> findByUser_IdAndActiveTrueOrderByDefaultAddressDescCreatedAtDesc(
            Long userId,
            Pageable pageable
    );
}
