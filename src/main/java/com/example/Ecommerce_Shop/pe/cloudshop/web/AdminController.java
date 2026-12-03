package com.example.Ecommerce_Shop.pe.cloudshop.web;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.InsufficientStockException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Coupon;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Shipment;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.AuditLogRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CategoryRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CouponRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.NotificationRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.PaymentRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ReviewRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ShipmentRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.security.CurrentUser;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CategoryService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CouponService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CustomerOrderService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.OrderDetailService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.ProductService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.ReviewService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.ShipmentService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.UserService;

@Controller
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final ProductService products;
    private final CategoryService categories;
    private final CustomerOrderService orders;
    private final OrderDetailService details;
    private final ShipmentService shipments;
    private final CouponService coupons;
    private final UserService users;
    private final ReviewService reviews;
    private final CurrentUser currentUser;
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
    private final com.example.Ecommerce_Shop.pe.cloudshop.service.AdminAccountService accounts;
    private final jakarta.validation.Validator validator;

    public AdminController(ProductService products, CategoryService categories, CustomerOrderService orders,
            OrderDetailService details, ShipmentService shipments, CouponService coupons, UserService users,
            ReviewService reviews, CurrentUser currentUser, ProductRepository productRepo,
            CategoryRepository categoryRepo, CustomerOrderRepository orderRepo, ShipmentRepository shipmentRepo,
            CouponRepository couponRepo, UserRepository userRepo, ReviewRepository reviewRepo,
            PaymentRepository paymentRepo, NotificationRepository notificationRepo, AuditLogRepository auditRepo,
            com.example.Ecommerce_Shop.pe.cloudshop.service.AdminAccountService accounts, jakarta.validation.Validator validator) {
        this.products = products;
        this.categories = categories;
        this.orders = orders;
        this.details = details;
        this.shipments = shipments;
        this.coupons = coupons;
        this.users = users;
        this.reviews = reviews;
        this.currentUser = currentUser;
        this.productRepo = productRepo;
        this.categoryRepo = categoryRepo;
        this.orderRepo = orderRepo;
        this.shipmentRepo = shipmentRepo;
        this.couponRepo = couponRepo;
        this.userRepo = userRepo;
        this.reviewRepo = reviewRepo;
        this.paymentRepo = paymentRepo;
        this.notificationRepo = notificationRepo;
        this.auditRepo = auditRepo;
        this.accounts = accounts;
        this.validator = validator;
    }

    private PageRequest page(int page) {
        return PageRequest.of(Math.max(0, Math.min(page, 10000)), 20, Sort.by(Sort.Direction.DESC, "id"));
    }

    @ModelAttribute
    public void navigation(Authentication authentication, jakarta.servlet.http.HttpServletRequest request, Model model) {
        model.addAttribute("adminPath", request.getRequestURI());
        model.addAttribute("adminOrderLabels", Map.of(
                "PENDING_PAYMENT", "Pendiente", "PROCESSING", "En proceso", "PAID", "Pagado",
                "REJECTED", "Rechazado", "EXPIRED", "Vencido", "CANCELLED", "Cancelado", "REFUNDED", "Reembolsado"));
        if (authentication != null && authentication.isAuthenticated()) {
            model.addAttribute("adminUser", currentUser.require(authentication));
        }
    }

    @GetMapping({"", "/"})
    public String dashboard(Model model) {
        model.addAttribute("productCount", productRepo.count());
        model.addAttribute("orderCount", orderRepo.count());
        model.addAttribute("userCount", userRepo.count());
        model.addAttribute("paidCount", orders.countByStatus(CustomerOrder.OrderStatus.PAID));
        model.addAttribute("paidTotal", orders.totalByStatus(CustomerOrder.OrderStatus.PAID));
        model.addAttribute("recentOrders", orderRepo.findAll(page(0)));
        model.addAttribute("pendingCount", orderRepo.countByStatus(CustomerOrder.OrderStatus.PENDING_PAYMENT));
        model.addAttribute("lowStockCount", productRepo.countByStockLessThanEqualAndActiveTrue(5));
        model.addAttribute("lowStock", productRepo.findByStockLessThanEqualAndActiveTrue(5,
                PageRequest.of(0, 4, Sort.by("stock"))));
        model.addAttribute("recentActivity", auditRepo.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 4))
                .map(event -> Map.of("actor", event.getUser() != null ? event.getUser().getFullName() : "Sistema",
                        "message", activityMessage(event), "createdAt", event.getCreatedAt())));

        LocalDate today = LocalDate.now(ZoneId.of("America/Lima"));
        long[] counts = new long[7];
        long maximum = 1;
        long weekTotal = 0;
        for (int index = 0; index < 7; index++) {
            LocalDate day = today.minusDays(6 - index);
            counts[index] = orderRepo.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                    day.atStartOfDay(), day.plusDays(1).atStartOfDay());
            maximum = Math.max(maximum, counts[index]);
            weekTotal += counts[index];
        }
        List<Map<String, Object>> chart = new ArrayList<>();
        DateTimeFormatter label = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es-PE"));
        for (int index = 0; index < 7; index++) {
            LocalDate day = today.minusDays(6 - index);
            chart.add(Map.of("label", day.format(label), "count", counts[index],
                    "height", counts[index] * 100 / maximum, "date", day.toString()));
        }
        model.addAttribute("orderChart", chart);
        model.addAttribute("weekTotal", weekTotal);
        model.addAttribute("today", today);
        return "admin/dashboard";
    }

    private String activityMessage(com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog event) {
        String description = event.getDescription();
        String message = description != null && !description.isBlank() ? description : event.getAction();
        if (description != null && (description.startsWith("/admin/") || description.startsWith("/api/admin/"))) {
            if (description.endsWith("/stock")) message = "Ajuste de stock de producto";
            else if (description.contains("/products")) message = "Gestión de productos";
            else if (description.contains("/categories")) message = "Gestión de categorías";
            else if (description.contains("/orders")) message = "Gestión de pedidos";
            else if (description.contains("/shipments")) message = "Gestión de envíos";
            else if (description.contains("/coupons")) message = "Gestión de cupones";
            else if (description.contains("/users")) message = "Gestión de usuarios";
            else if (description.contains("/reviews")) message = "Moderación de reseñas";
            else message = "Acción administrativa";
        }
        return event.getResult() == com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog.AuditResult.SUCCESS
                ? message : "Acción no completada: " + message;
    }

    @GetMapping("/products")
    public String productList(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "") String q, Model model) {
        String query = q.trim();
        model.addAttribute("q", query);
        model.addAttribute("items", query.isEmpty() ? productRepo.findAll(page(page))
                : productRepo.searchAdmin(query, page(page)));
        return "admin/products";
    }

    @GetMapping("/products/new")
    public String productNew(Model model) {
        model.addAttribute("item", new com.example.Ecommerce_Shop.pe.cloudshop.model.Product());
        model.addAttribute("categories", categories.findActive());
        return "admin/product-form";
    }

    @GetMapping("/products/{id}/edit")
    public String productEdit(@PathVariable Long id, Model model) {
        model.addAttribute("item", products.findById(id));
        model.addAttribute("categories", categories.findActive());
        return "admin/product-form";
    }

    @PostMapping("/products")
    public String productCreate(@RequestParam Long categoryId, @RequestParam String name,
            @RequestParam(required = false) String description, @RequestParam String sku,
            @RequestParam BigDecimal price, @RequestParam int stock,
            @RequestParam(required = false) String imageUrl) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.ProductCreateRequest(categoryId, name, description, sku, price, stock, blankToNull(imageUrl)));
        products.create(categoryId, name, description, sku, price, stock, blankToNull(imageUrl));
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}")
    public String productUpdate(@PathVariable Long id, @RequestParam Long categoryId,
            @RequestParam String name, @RequestParam(required = false) String description,
            @RequestParam String sku, @RequestParam BigDecimal price,
            @RequestParam(required = false) String imageUrl) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.ProductUpdateRequest(categoryId, name, description, sku, price, blankToNull(imageUrl)));
        products.update(id, categoryId, name, description, sku, price, blankToNull(imageUrl));
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/stock")
    public String stock(@PathVariable Long id, @RequestParam int change) {
        products.adjustStock(id, change);
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/deactivate")
    public String productDeactivate(@PathVariable Long id) {
        products.deactivate(id);
        return "redirect:/admin/products";
    }

    @PostMapping("/products/{id}/activate")
    public String productActivate(@PathVariable Long id) {
        products.activate(id);
        return "redirect:/admin/products";
    }

    @GetMapping("/categories")
    public String categoryList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", categoryRepo.findAll(page(page)));
        return "admin/categories";
    }

    @GetMapping("/categories/new")
    public String categoryNew(Model model) {
        model.addAttribute("item", new com.example.Ecommerce_Shop.pe.cloudshop.model.Category());
        return "admin/category-form";
    }

    @GetMapping("/categories/{id}/edit")
    public String categoryEdit(@PathVariable Long id, Model model) {
        model.addAttribute("item", categories.findById(id));
        return "admin/category-form";
    }

    @PostMapping("/categories")
    public String categoryCreate(@RequestParam String name, @RequestParam String slug,
            @RequestParam(required = false) String description, @RequestParam(required = false) String imageUrl) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CategoryCreateRequest(name, slug, description, blankToNull(imageUrl)));
        categories.create(name, slug, description, blankToNull(imageUrl));
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/{id}")
    public String categoryUpdate(@PathVariable Long id, @RequestParam String name, @RequestParam String slug,
            @RequestParam(required = false) String description, @RequestParam(required = false) String imageUrl,
            @RequestParam(defaultValue = "0") Integer displayOrder) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CategoryUpdateRequest(name, slug, description, blankToNull(imageUrl), displayOrder));
        categories.update(id, name, slug, description, blankToNull(imageUrl), displayOrder);
        return "redirect:/admin/categories";
    }

    @PostMapping("/categories/{id}/active")
    public String categoryActive(@PathVariable Long id, @RequestParam boolean active) {
        categories.setActive(id, active);
        return "redirect:/admin/categories";
    }

    @GetMapping("/orders")
    public String orderList(@RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date, Model model) {
        model.addAttribute("orderDate", date);
        model.addAttribute("items", date == null ? orderRepo.findAll(page(page))
                : orderRepo.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        date.atStartOfDay(), date.plusDays(1).atStartOfDay(), page(page)));
        return "admin/orders";
    }

    @GetMapping("/orders/{id}")
    public String orderDetail(@PathVariable Long id, Model model) {
        model.addAttribute("item", orders.findById(id));
        model.addAttribute("details", details.findByOrder(id));
        model.addAttribute("payments", paymentRepo.findByOrder_IdOrderByCreatedAtDesc(id));
        model.addAttribute("shipment", shipmentRepo.findByOrder_Id(id).orElse(null));
        return "admin/order-detail";
    }

    @PostMapping("/orders/{id}/cancel")
    public String orderCancel(@PathVariable Long id) {
        orders.cancel(id);
        return "redirect:/admin/orders/" + id;
    }

    @GetMapping("/shipments")
    public String shipmentList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", shipmentRepo.findAll(page(page)));
        return "admin/shipments";
    }

    @GetMapping("/shipments/new")
    public String shipmentNew(@RequestParam(required = false) Long orderId, Model model) {
        model.addAttribute("orderId", orderId);
        model.addAttribute("item", new Shipment());
        return "admin/shipment-form";
    }

    @GetMapping("/shipments/{id}/edit")
    public String shipmentEdit(@PathVariable Long id, Model model) {
        model.addAttribute("item", shipmentRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Envío", id)));
        return "admin/shipment-form";
    }

    @PostMapping("/shipments")
    public String shipmentCreate(@RequestParam Long orderId, @RequestParam(required = false) String carrier,
            @RequestParam String trackingNumber, @RequestParam(required = false) String trackingUrl,
            @RequestParam String deliveryAddress,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime estimatedDelivery) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.ShipmentCreateRequest(orderId, carrier, trackingNumber, blankToNull(trackingUrl), deliveryAddress, estimatedDelivery));
        shipments.create(orderId, carrier, trackingNumber, blankToNull(trackingUrl), deliveryAddress, estimatedDelivery);
        return "redirect:/admin/shipments";
    }

    @PostMapping("/shipments/{id}")
    public String shipmentUpdate(@PathVariable Long id, @RequestParam(required = false) String carrier,
            @RequestParam String trackingNumber, @RequestParam(required = false) String trackingUrl,
            @RequestParam String deliveryAddress,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime estimatedDelivery) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.ShipmentUpdateRequest(carrier, trackingNumber, blankToNull(trackingUrl), deliveryAddress, estimatedDelivery));
        shipments.update(id, carrier, trackingNumber, blankToNull(trackingUrl), deliveryAddress, estimatedDelivery);
        return "redirect:/admin/shipments";
    }

    @PostMapping("/shipments/{id}/status")
    public String shipmentStatus(@PathVariable Long id, @RequestParam Shipment.ShipmentStatus status) {
        shipments.changeStatus(id, status);
        return "redirect:/admin/shipments";
    }

    @GetMapping("/coupons")
    public String couponList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", couponRepo.findAll(page(page)));
        return "admin/coupons";
    }

    @GetMapping("/coupons/new")
    public String couponNew(Model model) {
        model.addAttribute("item", new Coupon());
        return "admin/coupon-form";
    }

    @GetMapping("/coupons/{id}/edit")
    public String couponEdit(@PathVariable Long id, Model model) {
        model.addAttribute("item", couponRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cupón", id)));
        return "admin/coupon-form";
    }

    @PostMapping("/coupons")
    public String couponCreate(@RequestParam String code, @RequestParam(required = false) String description,
            @RequestParam Coupon.DiscountType discountType, @RequestParam BigDecimal discountValue,
            @RequestParam(required = false) BigDecimal minimumPurchase,
            @RequestParam(required = false) BigDecimal maximumDiscount, @RequestParam Integer usageLimit,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startsAt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime expiresAt) {
        Coupon coupon = new Coupon();
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CouponCreateRequest(code, description, discountType, discountValue, minimumPurchase, maximumDiscount, usageLimit, startsAt, expiresAt));
        coupon.setCode(code);
        coupon.setDescription(description);
        coupon.setDiscountType(discountType);
        coupon.setDiscountValue(discountValue);
        coupon.setMinimumPurchase(minimumPurchase);
        coupon.setMaximumDiscount(maximumDiscount);
        coupon.setUsageLimit(usageLimit);
        coupon.setStartsAt(startsAt);
        coupon.setExpiresAt(expiresAt);
        coupons.create(coupon);
        return "redirect:/admin/coupons";
    }

    @PostMapping("/coupons/{id}")
    public String couponUpdate(@PathVariable Long id, @RequestParam(required = false) String description,
            @RequestParam Coupon.DiscountType discountType, @RequestParam BigDecimal discountValue,
            @RequestParam(required = false) BigDecimal minimumPurchase,
            @RequestParam(required = false) BigDecimal maximumDiscount, @RequestParam Integer usageLimit,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startsAt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime expiresAt) {
        validate(new com.example.Ecommerce_Shop.pe.cloudshop.dto.request.CouponUpdateRequest(description, discountType, discountValue, minimumPurchase, maximumDiscount, usageLimit, startsAt, expiresAt, true));
        coupons.update(id, description, discountType, discountValue, minimumPurchase, maximumDiscount,
                usageLimit, startsAt, expiresAt);
        return "redirect:/admin/coupons";
    }

    @PostMapping("/coupons/{id}/active")
    public String couponActive(@PathVariable Long id, @RequestParam boolean active) {
        coupons.setActive(id, active);
        return "redirect:/admin/coupons";
    }

    @GetMapping("/users")
    public String userList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", userRepo.findAll(page(page)));
        return "admin/users";
    }

    @PostMapping("/users/{id}/promote")
    public String promote(@PathVariable Long id, Authentication authentication) {
        accounts.promote(id, authentication);
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/disable")
    public String disable(@PathVariable Long id, Authentication authentication) {
        accounts.disable(id, authentication);
        return "redirect:/admin/users";
    }

    @PostMapping("/users/{id}/enable")
    public String enable(@PathVariable Long id) {
        accounts.enable(id);
        return "redirect:/admin/users";
    }

    @GetMapping("/reviews")
    public String reviewList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", reviewRepo.findAll(page(page)));
        return "admin/reviews";
    }

    @PostMapping("/reviews/{id}/approval")
    public String reviewApproval(@PathVariable Long id, @RequestParam boolean approved) {
        reviews.setApproved(id, approved);
        return "redirect:/admin/reviews";
    }

    @GetMapping("/payments")
    public String paymentList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", paymentRepo.findAll(page(page)));
        return "admin/payments";
    }

    @GetMapping("/notifications")
    public String notificationList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", notificationRepo.findAll(page(page)));
        return "admin/notifications";
    }

    @GetMapping("/audit")
    public String auditList(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("items", auditRepo.findAll(page(page)));
        return "admin/audit";
    }

    @ExceptionHandler({BusinessException.class, DuplicateResourceException.class,
            InsufficientStockException.class, ResourceNotFoundException.class, IllegalArgumentException.class})
    public String error(RuntimeException exception, Model model, jakarta.servlet.http.HttpServletResponse response) {
        response.setStatus(exception instanceof ResourceNotFoundException
                ? HttpStatus.NOT_FOUND.value() : HttpStatus.BAD_REQUEST.value());
        model.addAttribute("message", exception.getMessage());
        return "admin/error";
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private <T> void validate(T form) {
        var violations = validator.validate(form);
        if (!violations.isEmpty()) {
            throw new IllegalArgumentException(violations.stream().map(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .sorted().collect(java.util.stream.Collectors.joining("; ")));
        }
    }
}
