package com.example.Ecommerce_Shop.pe.cloudshop.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.AddCartItemRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CreateOrderRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CreatePaymentRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CouponCreateRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.OrderItemRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.ProductCreateRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.ReviewCreateRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.UserRegisterRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.response.UserResponse;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;

class DtoValidationTests {

    private static jakarta.validation.ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    @Test
    void registrationRequiresStrongPasswordAndCannotReceiveRole() {
        UserRegisterRequest weak = new UserRegisterRequest(
                "Cliente",
                "cliente@example.com",
                "simplepassword"
        );
        UserRegisterRequest valid = new UserRegisterRequest(
                "Cliente",
                "cliente@example.com",
                "SecurePass123!"
        );

        assertFalse(validator.validate(weak).isEmpty());
        assertTrue(validator.validate(valid).isEmpty());
        assertFalse(hasComponent(UserRegisterRequest.class, "role"));
        assertFalse(hasComponent(UserResponse.class, "password"));
    }

    @Test
    void productCreationRejectsNonPositivePriceAndNegativeStock() {
        ProductCreateRequest invalid = new ProductCreateRequest(
                1L,
                "Producto",
                null,
                "SKU-1",
                BigDecimal.ZERO,
                -1,
                null
        );

        assertFalse(validator.validate(invalid).isEmpty());
    }

    @Test
    void orderRequiresAtLeastOneLineAndPositiveQuantities() {
        assertFalse(validator.validate(new CreateOrderRequest(List.of())).isEmpty());
        assertFalse(validator.validate(new CreateOrderRequest(
                List.of(new OrderItemRequest(1L, 0))
        )).isEmpty());
        assertFalse(hasComponent(CreateOrderRequest.class, "total"));
    }

    @Test
    void cartQuantityMustBeWithinSupportedRange() {
        assertFalse(validator.validate(new AddCartItemRequest(1L, 0)).isEmpty());
        assertFalse(validator.validate(new AddCartItemRequest(1L, 101)).isEmpty());
        assertFalse(hasComponent(AddCartItemRequest.class, "price"));
        assertFalse(hasComponent(AddCartItemRequest.class, "subtotal"));
    }

    @Test
    void reviewRatingMustBeBetweenOneAndFive() {
        assertFalse(validator.validate(new ReviewCreateRequest(1L, 6, "Comentario")).isEmpty());
        assertFalse(hasComponent(ReviewCreateRequest.class, "approved"));
        assertFalse(hasComponent(ReviewCreateRequest.class, "verifiedPurchase"));
    }

    @Test
    void paymentRequestDoesNotAcceptAmountOrStatus() {
        assertFalse(validator.validate(new CreatePaymentRequest(null, "")).isEmpty());
        assertFalse(hasComponent(CreatePaymentRequest.class, "amount"));
        assertFalse(hasComponent(CreatePaymentRequest.class, "status"));
        assertFalse(hasComponent(CreatePaymentRequest.class, "currency"));
    }

    @Test
    void couponRequiresPositiveDiscountAndUsageLimit() {
        CouponCreateRequest invalid = new CouponCreateRequest(
                "SAVE",
                null,
                Coupon.DiscountType.PERCENTAGE,
                BigDecimal.ZERO,
                null,
                null,
                0,
                null,
                null
        );
        assertFalse(validator.validate(invalid).isEmpty());
    }

    private boolean hasComponent(Class<?> type, String componentName) {
        return Set.of(type.getRecordComponents()).stream()
                .anyMatch(component -> component.getName().equals(componentName));
    }
}
