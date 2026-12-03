package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CouponRepository;

@Service
public class CouponService {

    private final CouponRepository couponRepository;

    public CouponService(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Coupon create(Coupon coupon) {
        if (coupon == null || coupon.getCode() == null || coupon.getCode().isBlank()) {
            throw new IllegalArgumentException("El código del cupón es obligatorio");
        }
        String code = normalizeCode(coupon.getCode());
        validateLimits(coupon.getMinimumPurchase(), coupon.getMaximumDiscount());
        if (couponRepository.existsByCode(code)) {
            throw new DuplicateResourceException("El código de cupón ya existe");
        }
        if (coupon.getDiscountType() == null
                || coupon.getDiscountValue() == null
                || coupon.getDiscountValue().signum() <= 0
                || coupon.getUsageLimit() == null
                || coupon.getUsageLimit() < 1
                || coupon.getExpiresAt() == null) {
            throw new IllegalArgumentException("La configuración del cupón no es válida");
        }
        if (coupon.getDiscountType() == Coupon.DiscountType.PERCENTAGE
                && coupon.getDiscountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("El descuento porcentual no puede superar 100");
        }
        if (coupon.getStartsAt() == null) {
            coupon.setStartsAt(LocalDateTime.now());
        }
        if (!coupon.getExpiresAt().isAfter(coupon.getStartsAt())) {
            throw new IllegalArgumentException("La expiración debe ser posterior al inicio");
        }
        coupon.setCode(code);
        coupon.setUsageCount(0);
        return couponRepository.save(coupon);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Coupon update(Long id, String description, Coupon.DiscountType type, BigDecimal value,
            BigDecimal minimumPurchase, BigDecimal maximumDiscount, Integer usageLimit,
            LocalDateTime startsAt, LocalDateTime expiresAt) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cupón", id));
        validateLimits(minimumPurchase, maximumDiscount);
        if (type == null || value == null || value.signum() <= 0 || usageLimit == null
                || usageLimit < coupon.getUsageCount() || startsAt == null || expiresAt == null
                || !expiresAt.isAfter(startsAt)) {
            throw new IllegalArgumentException("La configuración del cupón no es válida");
        }
        if (type == Coupon.DiscountType.PERCENTAGE && value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("El descuento porcentual no puede superar 100");
        }
        coupon.setDescription(description);
        coupon.setDiscountType(type);
        coupon.setDiscountValue(value);
        coupon.setMinimumPurchase(minimumPurchase);
        coupon.setMaximumDiscount(maximumDiscount);
        coupon.setUsageLimit(usageLimit);
        coupon.setStartsAt(startsAt);
        coupon.setExpiresAt(expiresAt);
        return couponRepository.save(coupon);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void setActive(Long id, boolean active) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cupón", id));
        coupon.setActive(active);
        couponRepository.save(coupon);
    }

    @Transactional(readOnly = true)
    public Optional<Coupon> findByCode(String code) {
        return couponRepository.findByCode(normalizeCode(code));
    }

    @Transactional(readOnly = true)
    public Page<Coupon> findUsable(Pageable pageable) {
        return couponRepository.findUsableAt(LocalDateTime.now(), pageable);
    }

    @Transactional(readOnly = true)
    public Coupon validate(String code, BigDecimal purchaseAmount) {
        validatePurchaseAmount(purchaseAmount);
        Coupon coupon = couponRepository.findByCode(normalizeCode(code))
                .orElseThrow(() -> new ResourceNotFoundException("Cupón", code));
        validateUsable(coupon, purchaseAmount, LocalDateTime.now());
        return coupon;
    }

    @Transactional(readOnly = true)
    public BigDecimal calculateDiscount(String code, BigDecimal purchaseAmount) {
        Coupon coupon = validate(code, purchaseAmount);
        return discountFor(coupon, purchaseAmount);
    }

    BigDecimal discountFor(Coupon coupon, BigDecimal purchaseAmount) {
        BigDecimal discount = coupon.getDiscountType() == Coupon.DiscountType.PERCENTAGE
                ? purchaseAmount.multiply(coupon.getDiscountValue())
                        .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                : coupon.getDiscountValue();
        if (coupon.getMaximumDiscount() != null) {
            discount = discount.min(coupon.getMaximumDiscount());
        }
        return discount.min(purchaseAmount);
    }

    @Transactional
    public Coupon recordUsage(String code, BigDecimal purchaseAmount) {
        validatePurchaseAmount(purchaseAmount);
        Coupon coupon = couponRepository.findByCodeForUpdate(normalizeCode(code))
                .orElseThrow(() -> new ResourceNotFoundException("Cupón", code));
        validateUsable(coupon, purchaseAmount, LocalDateTime.now());
        coupon.setUsageCount(Math.addExact(coupon.getUsageCount(), 1));
        return couponRepository.save(coupon);
    }

    private void validateUsable(Coupon coupon, BigDecimal amount, LocalDateTime now) {
        if (!coupon.isActive()
                || coupon.getStartsAt().isAfter(now)
                || coupon.getExpiresAt().isBefore(now)
                || coupon.getUsageCount() >= coupon.getUsageLimit()) {
            throw new BusinessException("El cupón no está vigente o alcanzó su límite de uso");
        }
        if (coupon.getMinimumPurchase() != null
                && amount.compareTo(coupon.getMinimumPurchase()) < 0) {
            throw new BusinessException("La compra no alcanza el mínimo requerido por el cupón");
        }
    }

    private void validatePurchaseAmount(BigDecimal amount) {
        if (amount == null || amount.signum() < 0) {
            throw new IllegalArgumentException("El importe de compra no es válido");
        }
    }

    private void validateLimits(BigDecimal minimumPurchase, BigDecimal maximumDiscount) {
        if (minimumPurchase != null && minimumPurchase.signum() < 0
                || maximumDiscount != null && maximumDiscount.signum() <= 0) {
            throw new IllegalArgumentException("Los límites del cupón no son válidos");
        }
    }

    private String normalizeCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("El código del cupón es obligatorio");
        }
        return code.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
