package com.example.Ecommerce_Shop.pe.cloudshop.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.*;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.response.*;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.security.CurrentUser;
import com.example.Ecommerce_Shop.pe.cloudshop.service.*;

/** JSON API uses the same session, CSRF protection and service authorization as the store. */
@RestController
@RequestMapping("/api")
@Transactional
public class CustomerApiController {
    private final CurrentUser current;
    private final UserService users;
    private final ProductService products;
    private final CategoryService categories;
    private final CartService carts;
    private final CartItemService items;
    private final AddressService addresses;
    private final WishlistService wishlist;
    private final ReviewService reviews;
    private final NotificationService notifications;
    private final CustomerOrderService orders;
    private final CheckoutService checkout;
    private final DemoPaymentService payments;
    private final ShipmentService shipments;
    private final PaymentService paymentHistory;

    public CustomerApiController(CurrentUser current, UserService users, ProductService products,
            CategoryService categories, CartService carts, CartItemService items, AddressService addresses,
            WishlistService wishlist, ReviewService reviews, NotificationService notifications,
            CustomerOrderService orders, CheckoutService checkout, DemoPaymentService payments,
            ShipmentService shipments, PaymentService paymentHistory) {
        this.current = current; this.users = users; this.products = products; this.categories = categories;
        this.carts = carts; this.items = items; this.addresses = addresses; this.wishlist = wishlist;
        this.reviews = reviews; this.notifications = notifications; this.orders = orders;
        this.checkout = checkout; this.payments = payments; this.shipments = shipments;
        this.paymentHistory = paymentHistory;
    }

    private Long userId(Authentication auth) { return current.require(auth).getId(); }
    private PageRequest page(int page) { return PageRequest.of(Math.max(0, Math.min(page, 10000)), 20); }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "parameterName", token.getParameterName(), "token", token.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public UserService.UserProfile register(@Valid @RequestBody UserRegisterRequest r) {
        return users.register(r.fullName(), r.email(), r.password());
    }

    @GetMapping("/products")
    public Page<ProductResponse> products(@RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) java.math.BigDecimal minPrice,
            @RequestParam(required = false) java.math.BigDecimal maxPrice,
            @RequestParam(defaultValue = "false") boolean inStock,
            @RequestParam(defaultValue = "relevance") String sort) {
        var ordering = switch (sort) {
            case "price-asc" -> org.springframework.data.domain.Sort.by("price").ascending();
            case "price-desc" -> org.springframework.data.domain.Sort.by("price").descending();
            case "newest" -> org.springframework.data.domain.Sort.by("createdAt").descending();
            case "relevance" -> org.springframework.data.domain.Sort.by("id").ascending();
            default -> throw new IllegalArgumentException("Orden de catálogo inválido");
        };
        return products.filterCatalog(q, categoryId, minPrice, maxPrice, inStock,
                PageRequest.of(Math.max(0, Math.min(page, 10000)), 12, ordering.and(org.springframework.data.domain.Sort.by("id"))))
                .map(ProductResponse::from);
    }

    @GetMapping("/shop-config")
    public Map<String, Object> shopConfig(@org.springframework.beans.factory.annotation.Value("${app.demo-payment.enabled:false}") boolean demoPaymentEnabled) {
        return Map.of("currency", "PEN", "demoPaymentEnabled", demoPaymentEnabled);
    }

    @GetMapping("/products/{id}")
    public ProductResponse product(@PathVariable Long id) {
        var product = products.findById(id);
        if (!product.isActive() || !product.getCategory().isActive()) throw new ResourceNotFoundException("Producto", id);
        return ProductResponse.from(product);
    }

    @GetMapping("/categories")
    public List<CategoryResponse> categories() { return categories.findActive().stream().map(CategoryResponse::from).toList(); }

    @GetMapping("/products/{id}/reviews")
    public Page<ReviewResponse> reviews(@PathVariable Long id, @RequestParam(defaultValue = "0") int page) {
        product(id);
        return reviews.findByProduct(id, page(page)).map(ReviewResponse::from);
    }

    @GetMapping("/me")
    public UserService.UserProfile me(Authentication auth) { return users.findById(userId(auth)); }

    @PutMapping("/me")
    public UserService.UserProfile update(@Valid @RequestBody UserUpdateRequest r, Authentication auth,
            jakarta.servlet.http.HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) {
        var user = current.require(auth);
        boolean changed = !user.getEmail().equalsIgnoreCase(r.email().trim());
        var profile = users.updateProfile(user.getId(), r.fullName(), r.email());
        if (changed) new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler().logout(request, response, auth);
        return profile;
    }

    @PutMapping("/me/password")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void password(@Valid @RequestBody ChangePasswordRequest r, Authentication auth,
            jakarta.servlet.http.HttpServletRequest request, jakarta.servlet.http.HttpServletResponse response) {
        users.changePassword(userId(auth), r.currentPassword(), r.newPassword());
        new org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler().logout(request, response, auth);
    }

    @GetMapping("/cart")
    public CartResponse cart(Authentication auth) { return CartResponse.from(carts.createForUser(userId(auth))); }

    @PostMapping("/cart/items")
    public CartItemResponse add(@Valid @RequestBody AddCartItemRequest r, Authentication auth) {
        Long id = userId(auth); carts.createForUser(id);
        return CartItemResponse.from(items.addProduct(id, r.productId(), r.quantity()));
    }

    @PutMapping("/cart/items/{id}")
    public CartItemResponse quantity(@PathVariable Long id, @Valid @RequestBody UpdateCartItemRequest r, Authentication auth) {
        return CartItemResponse.from(items.updateQuantity(userId(auth), id, r.quantity()));
    }

    @DeleteMapping("/cart/items/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id, Authentication auth) { items.remove(userId(auth), id); }

    @DeleteMapping("/cart")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void clear(Authentication auth) { carts.clear(userId(auth)); }

    @GetMapping("/addresses")
    public List<AddressResponse> addresses(Authentication auth) { return addresses.findByUser(userId(auth)).stream().map(AddressResponse::from).toList(); }

    @PostMapping("/addresses")
    @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public AddressResponse address(@Valid @RequestBody AddressCreateRequest r, Authentication auth) {
        return AddressResponse.from(addresses.create(userId(auth), r.alias(), r.street(), r.district(), r.city(),
                r.department(), r.postalCode(), r.reference(), r.makeDefault()));
    }

    @PutMapping("/addresses/{id}")
    public AddressResponse addressUpdate(@PathVariable Long id, @Valid @RequestBody AddressUpdateRequest r, Authentication auth) {
        return AddressResponse.from(addresses.update(userId(auth), id, r.alias(), r.street(), r.district(), r.city(), r.department(), r.postalCode(), r.reference()));
    }

    @PostMapping("/addresses/{id}/default")
    public AddressResponse addressDefault(@PathVariable Long id, Authentication auth) { return AddressResponse.from(addresses.setDefault(userId(auth), id)); }

    @DeleteMapping("/addresses/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void addressDelete(@PathVariable Long id, Authentication auth) { addresses.deactivate(userId(auth), id); }

    @GetMapping("/wishlist")
    public List<ProductResponse> wishlist(Authentication auth) { return wishlist.findProducts(userId(auth)).stream().map(ProductResponse::from).toList(); }

    @PostMapping("/wishlist")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void wishlistAdd(@Valid @RequestBody WishlistProductRequest r, Authentication auth) { wishlist.addProduct(userId(auth), r.productId()); }

    @DeleteMapping("/wishlist/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void wishlistDelete(@PathVariable Long id, Authentication auth) { wishlist.removeProduct(userId(auth), id); }

    @PostMapping("/reviews")
    public ReviewResponse review(@Valid @RequestBody ReviewCreateRequest r, Authentication auth) {
        return ReviewResponse.from(reviews.create(userId(auth), r.productId(), r.rating(), r.comment()));
    }

    public record CheckoutRequest(@NotNull @Positive Long addressId, @NotBlank String checkoutToken, String couponCode) {}

    @GetMapping("/checkout/token")
    public Map<String, String> checkoutToken() { return Map.of("checkoutToken", UUID.randomUUID().toString()); }

    @PostMapping("/orders")
    public CustomerOrderResponse checkout(@Valid @RequestBody CheckoutRequest r, Authentication auth) {
        return CustomerOrderResponse.from(checkout.placeOrder(userId(auth), r.addressId(), r.checkoutToken(), r.couponCode()));
    }

    @GetMapping("/orders")
    public Page<OrderSummaryResponse> orders(Authentication auth, @RequestParam(defaultValue = "0") int page) {
        return orders.history(userId(auth), page(page)).map(OrderSummaryResponse::from);
    }

    @GetMapping("/orders/{id}")
    public CustomerOrderResponse order(@PathVariable Long id) { return CustomerOrderResponse.from(orders.findById(id)); }

    @PostMapping("/orders/{id}/cancel")
    public CustomerOrderResponse cancel(@PathVariable Long id) { return CustomerOrderResponse.from(orders.cancel(id)); }

    @PostMapping("/orders/{id}/demo-payment")
    public PaymentResponse pay(@PathVariable Long id) { return PaymentResponse.from(payments.confirm(id)); }

    @GetMapping("/orders/{id}/payments")
    public List<PaymentResponse> payments(@PathVariable Long id) { return paymentHistory.findByOrder(id).stream().map(PaymentResponse::from).toList(); }

    @GetMapping("/orders/{id}/shipment")
    public ShipmentResponse shipment(@PathVariable Long id) { return ShipmentResponse.from(shipments.findByOrder(id)); }

    @GetMapping("/notifications")
    public Page<NotificationResponse> notifications(Authentication auth, @RequestParam(defaultValue = "0") int page) {
        return notifications.findByUser(userId(auth), page(page)).map(NotificationResponse::from);
    }

    @PostMapping("/notifications/{id}/read")
    public NotificationResponse read(@PathVariable Long id, Authentication auth) { return NotificationResponse.from(notifications.markRead(userId(auth), id)); }
}
