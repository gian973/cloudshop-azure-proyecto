package com.example.Ecommerce_Shop.pe.cloudshop.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.*;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.response.*;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Shipment;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.*;
import com.example.Ecommerce_Shop.pe.cloudshop.service.*;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Transactional
public class AdminApiController {
    private final ProductService products;
    private final CategoryService categories;
    private final CustomerOrderService orders;
    private final ShipmentService shipments;
    private final CouponService coupons;
    private final ReviewService reviews;
    private final ProductRepository productRepo;
    private final CategoryRepository categoryRepo;
    private final CustomerOrderRepository orderRepo;
    private final ShipmentRepository shipmentRepo;
    private final CouponRepository couponRepo;
    private final UserRepository userRepo;
    private final ReviewRepository reviewRepo;
    private final PaymentRepository paymentRepo;
    private final NotificationRepository notificationRepo;
    private final AuditLogRepository auditRepo;
    private final AdminAccountService admin;

    public AdminApiController(ProductService products, CategoryService categories, CustomerOrderService orders,
            ShipmentService shipments, CouponService coupons, ReviewService reviews, ProductRepository productRepo,
            CategoryRepository categoryRepo, CustomerOrderRepository orderRepo, ShipmentRepository shipmentRepo,
            CouponRepository couponRepo, UserRepository userRepo, ReviewRepository reviewRepo,
            PaymentRepository paymentRepo, NotificationRepository notificationRepo, AuditLogRepository auditRepo,
            AdminAccountService admin) {
        this.products = products; this.categories = categories; this.orders = orders; this.shipments = shipments;
        this.coupons = coupons; this.reviews = reviews; this.productRepo = productRepo; this.categoryRepo = categoryRepo;
        this.orderRepo = orderRepo; this.shipmentRepo = shipmentRepo; this.couponRepo = couponRepo;
        this.userRepo = userRepo; this.reviewRepo = reviewRepo; this.paymentRepo = paymentRepo;
        this.notificationRepo = notificationRepo; this.auditRepo = auditRepo; this.admin = admin;
    }

    private PageRequest page(int page) { return PageRequest.of(Math.max(0, Math.min(page, 10000)), 20, Sort.by(Sort.Direction.DESC, "id")); }

    @GetMapping("/products")
    public Page<ProductResponse> products(@RequestParam(defaultValue = "0") int page) { return productRepo.findAll(page(page)).map(ProductResponse::from); }
    @PostMapping("/products")
    public ProductResponse create(@Valid @RequestBody ProductCreateRequest r) {
        return ProductResponse.from(products.create(r.categoryId(), r.name(), r.description(), r.sku(), r.price(), r.stock(), r.imageUrl()));
    }
    @PutMapping("/products/{id}")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductUpdateRequest r) {
        return ProductResponse.from(products.update(id, r.categoryId(), r.name(), r.description(), r.sku(), r.price(), r.imageUrl()));
    }
    @PostMapping("/products/{id}/stock")
    public ProductResponse stock(@PathVariable Long id, @RequestParam int change) { return ProductResponse.from(products.adjustStock(id, change)); }
    @PostMapping("/products/{id}/active")
    public void productActive(@PathVariable Long id, @RequestParam boolean active) { if (active) products.activate(id); else products.deactivate(id); }

    @GetMapping("/categories")
    public Page<CategoryResponse> categories(@RequestParam(defaultValue = "0") int page) { return categoryRepo.findAll(page(page)).map(CategoryResponse::from); }
    @PostMapping("/categories")
    public CategoryResponse createCategory(@Valid @RequestBody CategoryCreateRequest r) {
        return CategoryResponse.from(categories.create(r.name(), r.slug(), r.description(), r.imageUrl()));
    }
    @PutMapping("/categories/{id}")
    public CategoryResponse updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryUpdateRequest r) {
        return CategoryResponse.from(categories.update(id, r.name(), r.slug(), r.description(), r.imageUrl(), r.displayOrder()));
    }
    @PostMapping("/categories/{id}/active")
    public CategoryResponse categoryActive(@PathVariable Long id, @RequestParam boolean active) { return CategoryResponse.from(categories.setActive(id, active)); }

    @GetMapping("/orders")
    public Page<OrderSummaryResponse> orders(@RequestParam(defaultValue = "0") int page) { return orderRepo.findAll(page(page)).map(OrderSummaryResponse::from); }
    @GetMapping("/orders/{id}")
    public CustomerOrderResponse order(@PathVariable Long id) { return CustomerOrderResponse.from(orders.findById(id)); }
    @PostMapping("/orders/{id}/cancel")
    public CustomerOrderResponse cancel(@PathVariable Long id) { return CustomerOrderResponse.from(orders.cancel(id)); }

    @GetMapping("/shipments")
    public Page<ShipmentResponse> shipments(@RequestParam(defaultValue = "0") int page) { return shipmentRepo.findAll(page(page)).map(ShipmentResponse::from); }
    @PostMapping("/shipments")
    public ShipmentResponse createShipment(@Valid @RequestBody ShipmentCreateRequest r) {
        return ShipmentResponse.from(shipments.create(r.orderId(), r.carrier(), r.trackingNumber(), r.trackingUrl(), r.deliveryAddress(), r.estimatedDelivery()));
    }
    @PutMapping("/shipments/{id}")
    public ShipmentResponse updateShipment(@PathVariable Long id, @Valid @RequestBody ShipmentUpdateRequest r) {
        return ShipmentResponse.from(shipments.update(id, r.carrier(), r.trackingNumber(), r.trackingUrl(), r.deliveryAddress(), r.estimatedDelivery()));
    }
    @PostMapping("/shipments/{id}/status")
    public ShipmentResponse shipmentStatus(@PathVariable Long id, @RequestParam Shipment.ShipmentStatus status) { return ShipmentResponse.from(shipments.changeStatus(id, status)); }

    @GetMapping("/coupons")
    public Page<CouponResponse> coupons(@RequestParam(defaultValue = "0") int page) { return couponRepo.findAll(page(page)).map(CouponResponse::from); }
    @PostMapping("/coupons")
    public CouponResponse createCoupon(@Valid @RequestBody CouponCreateRequest r) {
        Coupon coupon = new Coupon();
        coupon.setCode(r.code()); coupon.setDescription(r.description()); coupon.setDiscountType(r.discountType());
        coupon.setDiscountValue(r.discountValue()); coupon.setMinimumPurchase(r.minimumPurchase());
        coupon.setMaximumDiscount(r.maximumDiscount()); coupon.setUsageLimit(r.usageLimit());
        coupon.setStartsAt(r.startsAt()); coupon.setExpiresAt(r.expiresAt());
        return CouponResponse.from(coupons.create(coupon));
    }
    @PutMapping("/coupons/{id}")
    public CouponResponse updateCoupon(@PathVariable Long id, @Valid @RequestBody CouponUpdateRequest r) {
        Coupon coupon = coupons.update(id, r.description(), r.discountType(), r.discountValue(), r.minimumPurchase(),
                r.maximumDiscount(), r.usageLimit(), r.startsAt(), r.expiresAt());
        coupons.setActive(id, r.active());
        return CouponResponse.from(coupon);
    }
    @PostMapping("/coupons/{id}/active")
    public void couponActive(@PathVariable Long id, @RequestParam boolean active) { coupons.setActive(id, active); }

    @GetMapping("/users")
    public Page<UserResponse> users(@RequestParam(defaultValue = "0") int page) { return userRepo.findAll(page(page)).map(UserResponse::from); }
    @PostMapping("/users/{id}/promote")
    public void promote(@PathVariable Long id, Authentication auth) { admin.promote(id, auth); }
    @PostMapping("/users/{id}/disable")
    public void disable(@PathVariable Long id, Authentication auth) { admin.disable(id, auth); }
    @PostMapping("/users/{id}/enable")
    public void enable(@PathVariable Long id) { admin.enable(id); }

    @GetMapping("/reviews")
    public Page<ReviewResponse> reviews(@RequestParam(defaultValue = "0") int page) { return reviewRepo.findAll(page(page)).map(ReviewResponse::from); }
    @PostMapping("/reviews/{id}/approval")
    public ReviewResponse approval(@PathVariable Long id, @RequestParam boolean approved) { return ReviewResponse.from(reviews.setApproved(id, approved)); }
    @GetMapping("/payments")
    public Page<PaymentResponse> payments(@RequestParam(defaultValue = "0") int page) { return paymentRepo.findAll(page(page)).map(PaymentResponse::from); }
    @GetMapping("/notifications")
    public Page<NotificationResponse> notifications(@RequestParam(defaultValue = "0") int page) { return notificationRepo.findAll(page(page)).map(NotificationResponse::from); }
    @GetMapping("/audit")
    public Page<AuditLogResponse> audit(@RequestParam(defaultValue = "0") int page) { return auditRepo.findAll(page(page)).map(AuditLogResponse::from); }
}
