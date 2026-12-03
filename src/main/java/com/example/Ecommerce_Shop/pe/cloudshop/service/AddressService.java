package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Address;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.AddressRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;

    public AddressService(AddressRepository addressRepository, UserRepository userRepository) {
        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Address create(
            Long userId,
            String alias,
            String street,
            String district,
            String city,
            String department,
            String postalCode,
            String reference,
            boolean makeDefault
    ) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", userId));
        Address address = new Address();
        address.setUser(user);
        applyAddressFields(address, alias, street, district, city, department, postalCode, reference);
        address.setActive(true);
        if (makeDefault) {
            clearDefaultAddresses(userId);
        }
        address.setDefaultAddress(makeDefault);
        return addressRepository.save(address);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Address update(
            Long userId,
            Long addressId,
            String alias,
            String street,
            String district,
            String city,
            String department,
            String postalCode,
            String reference
    ) {
        Address address = getOwnedAddress(userId, addressId);
        applyAddressFields(address, alias, street, district, city, department, postalCode, reference);
        return addressRepository.save(address);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public List<Address> findByUser(Long userId) {
        return addressRepository.findByUser_IdAndActiveTrueOrderByDefaultAddressDescCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Page<Address> findByUser(Long userId, Pageable pageable) {
        return addressRepository.findByUser_IdAndActiveTrueOrderByDefaultAddressDescCreatedAtDesc(
                userId,
                pageable
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Address findDefault(Long userId) {
        return addressRepository.findByUser_IdAndDefaultAddressTrueAndActiveTrue(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Dirección predeterminada", userId));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Address setDefault(Long userId, Long addressId) {
        Address address = getOwnedAddress(userId, addressId);
        if (!address.isActive()) {
            throw new IllegalArgumentException("No se puede establecer como predeterminada una dirección inactiva");
        }
        clearDefaultAddresses(userId);
        address.setDefaultAddress(true);
        return addressRepository.save(address);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public void deactivate(Long userId, Long addressId) {
        Address address = getOwnedAddress(userId, addressId);
        address.setActive(false);
        address.setDefaultAddress(false);
        addressRepository.save(address);
    }

    private Address getOwnedAddress(Long userId, Long addressId) {
        Address address = addressRepository.findById(addressId)
                .orElseThrow(() -> new ResourceNotFoundException("Dirección", addressId));
        if (!address.getUser().getId().equals(userId)) {
            throw new ResourceNotFoundException("Dirección", addressId);
        }
        return address;
    }

    private void clearDefaultAddresses(Long userId) {
        addressRepository.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .filter(Address::isDefaultAddress)
                .forEach(address -> address.setDefaultAddress(false));
    }

    private void applyAddressFields(
            Address address,
            String alias,
            String street,
            String district,
            String city,
            String department,
            String postalCode,
            String reference
    ) {
        address.setAlias(requireText(alias, "Alias"));
        address.setStreet(requireText(street, "Dirección"));
        address.setDistrict(requireText(district, "Distrito"));
        address.setCity(requireText(city, "Ciudad"));
        address.setDepartment(requireText(department, "Departamento"));
        address.setPostalCode(postalCode);
        address.setReference(reference);
    }

    private String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " es obligatorio");
        }
        return value.trim();
    }
}
