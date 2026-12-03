package com.example.Ecommerce_Shop.pe.cloudshop.web;

import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.AddCartItemRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.AddressCreateRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.UserRegisterRequest;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.InsufficientStockException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.PaymentException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.security.CurrentUser;
import com.example.Ecommerce_Shop.pe.cloudshop.service.AddressService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CartItemService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CartService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CheckoutService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CustomerOrderService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.DemoPaymentService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.OrderDetailService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.ProductService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.UserService;

@Controller
public class StoreController {

    private final UserService users;
    private final ProductService products;
    private final CartService carts;
    private final CartItemService cartItems;
    private final AddressService addresses;
    private final CheckoutService checkout;
    private final CustomerOrderService orders;
    private final OrderDetailService details;
    private final DemoPaymentService demoPayment;
    private final CurrentUser currentUser;
    private final com.example.Ecommerce_Shop.pe.cloudshop.repository.ShipmentRepository shipmentRepo;
    private final boolean demoPaymentEnabled;

    public StoreController(UserService users, ProductService products, CartService carts,
            CartItemService cartItems, AddressService addresses, CheckoutService checkout,
            CustomerOrderService orders, OrderDetailService details, DemoPaymentService demoPayment,
            CurrentUser currentUser, @Value("${app.demo-payment.enabled:false}") boolean demoPaymentEnabled,
            com.example.Ecommerce_Shop.pe.cloudshop.repository.ShipmentRepository shipmentRepo) {
        this.users = users;
        this.products = products;
        this.carts = carts;
        this.cartItems = cartItems;
        this.addresses = addresses;
        this.checkout = checkout;
        this.orders = orders;
        this.details = details;
        this.demoPayment = demoPayment;
        this.currentUser = currentUser;
        this.demoPaymentEnabled = demoPaymentEnabled;
        this.shipmentRepo = shipmentRepo;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/shop/";
    }

    @GetMapping({"/shop", "/shop/"})
    public String storefront() {
        return "forward:/shop/index.html";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new UserRegisterRequest("", "", ""));
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") UserRegisterRequest form,
            BindingResult errors) {
        if (errors.hasErrors()) {
            return "register";
        }
        users.register(form.fullName(), form.email(), form.password());
        return "redirect:/login?registered";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/catalog")
    public String catalog(@RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page, Model model) {
        var paging = PageRequest.of(Math.max(0, Math.min(page, 10000)), 20);
        model.addAttribute("products", q == null || q.isBlank()
                ? products.findCatalog(paging)
                : products.searchActive(q, paging));
        model.addAttribute("q", q == null ? "" : q);
        return "catalog";
    }

    @GetMapping("/cart")
    public String cart(Authentication authentication, Model model) {
        Long userId = userId(authentication);
        carts.createForUser(userId);
        model.addAttribute("items", cartItems.findByUser(userId));
        model.addAttribute("total", carts.calculateTotal(userId));
        return "cart";
    }

    @PostMapping("/cart/items")
    public String addToCart(@Valid @ModelAttribute AddCartItemRequest request,
            BindingResult errors, Authentication authentication) {
        if (errors.hasErrors()) {
            throw new IllegalArgumentException("Producto o cantidad inválidos");
        }
        Long userId = userId(authentication);
        carts.createForUser(userId);
        cartItems.addProduct(userId, request.productId(), request.quantity());
        return "redirect:/cart";
    }

    @PostMapping("/cart/items/{itemId}/delete")
    public String removeFromCart(@PathVariable Long itemId, Authentication authentication) {
        cartItems.remove(userId(authentication), itemId);
        return "redirect:/cart";
    }

    @GetMapping("/addresses/new")
    public String addressForm(Model model) {
        model.addAttribute("form", new AddressCreateRequest("", "", "", "", "", "", "", true));
        return "address";
    }

    @PostMapping("/addresses")
    public String addAddress(@Valid @ModelAttribute("form") AddressCreateRequest form,
            BindingResult errors, Authentication authentication) {
        if (errors.hasErrors()) {
            return "address";
        }
        addresses.create(userId(authentication), form.alias(), form.street(), form.district(),
                form.city(), form.department(), form.postalCode(), form.reference(), form.makeDefault());
        return "redirect:/checkout";
    }

    @GetMapping("/checkout")
    public String checkout(Authentication authentication, Model model) {
        Long userId = userId(authentication);
        carts.createForUser(userId);
        carts.validateAvailability(userId);
        model.addAttribute("items", cartItems.findByUser(userId));
        model.addAttribute("total", carts.calculateTotal(userId));
        model.addAttribute("addresses", addresses.findByUser(userId));
        model.addAttribute("checkoutToken", UUID.randomUUID().toString());
        return "checkout";
    }

    @PostMapping("/checkout")
    public String placeOrder(@RequestParam Long addressId, @RequestParam String checkoutToken,
            @RequestParam(required = false) String couponCode, Authentication authentication) {
        CustomerOrder order = checkout.placeOrder(userId(authentication), addressId, checkoutToken, couponCode);
        return "redirect:/orders/" + order.getId();
    }

    @GetMapping("/orders")
    public String orderHistory(@RequestParam(defaultValue = "0") int page, Authentication authentication, Model model) {
        model.addAttribute("orders", orders.history(userId(authentication), PageRequest.of(Math.max(0, Math.min(page, 10000)), 20)));
        return "orders";
    }

    @GetMapping("/orders/{orderId}")
    public String order(@PathVariable Long orderId, Model model) {
        model.addAttribute("order", orders.findById(orderId));
        model.addAttribute("details", details.findByOrder(orderId));
        model.addAttribute("shipment", shipmentRepo.findByOrder_Id(orderId).orElse(null));
        model.addAttribute("demoPaymentEnabled", demoPaymentEnabled);
        return "order";
    }

    @PostMapping("/orders/{orderId}/demo-payment")
    public String pay(@PathVariable Long orderId) {
        demoPayment.confirm(orderId);
        return "redirect:/orders/" + orderId;
    }

    @ExceptionHandler({BusinessException.class, DuplicateResourceException.class,
            InsufficientStockException.class, PaymentException.class,
            ResourceNotFoundException.class, IllegalArgumentException.class})
    public String businessError(RuntimeException exception, Model model,
            jakarta.servlet.http.HttpServletResponse response) {
        response.setStatus(exception instanceof ResourceNotFoundException
                ? HttpStatus.NOT_FOUND.value() : HttpStatus.BAD_REQUEST.value());
        model.addAttribute("message", exception.getMessage());
        return "error";
    }

    private Long userId(Authentication authentication) {
        User user = currentUser.require(authentication);
        return user.getId();
    }
}
