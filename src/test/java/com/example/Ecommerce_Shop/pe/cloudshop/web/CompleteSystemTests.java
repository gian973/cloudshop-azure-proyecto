package com.example.Ecommerce_Shop.pe.cloudshop.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.math.BigDecimal;
import java.util.UUID;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import com.example.Ecommerce_Shop.pe.cloudshop.EcommerceShopApplication;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.*;

@SpringBootTest(classes = EcommerceShopApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompleteSystemTests {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired CustomerOrderRepository orders;
    @Autowired CartItemRepository cartItems;
    @Autowired AddressRepository addresses;
    @Autowired CouponRepository coupons;
    @Autowired ReviewRepository reviews;
    @Autowired NotificationRepository notifications;
    @Autowired PasswordEncoder encoder;
    Cookie[] buyer, other, admin;
    String email;
    Long userId, productId;
    String suffix;

    @BeforeEach
    void setup() throws Exception {
        suffix = Long.toString(System.nanoTime());
        email = "complete" + suffix + "@example.com";
        userId = createUser(email, User.Role.CLIENTE);
        createUser("other" + suffix + "@example.com", User.Role.CLIENTE);
        createUser("admin" + suffix + "@example.com", User.Role.ADMIN);
        buyer = login(email, "SecurePass123!");
        other = login("other" + suffix + "@example.com", "SecurePass123!");
        admin = login("admin" + suffix + "@example.com", "SecurePass123!");
        productId = products.findBySku("DEMO-AUR-001").orElseThrow().getId();
    }

    private Long createUser(String email, User.Role role) {
        User user = new User(); user.setEmail(email); user.setFullName("Cliente de prueba");
        user.setPassword(encoder.encode("SecurePass123!")); user.setRole(role);
        return users.save(user).getId();
    }
    private Cookie[] login(String email, String password) throws Exception {
        return mvc.perform(post("/login").with(csrf()).param("email", email).param("password", password))
                .andExpect(redirectedUrl("/catalog")).andReturn().getResponse().getCookies();
    }
    private void addProduct() throws Exception {
        mvc.perform(post("/api/cart/items").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":" + productId + ",\"quantity\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantity").value(1));
    }
    private Long address() throws Exception {
        mvc.perform(post("/api/addresses").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"alias\":\"Casa\",\"street\":\"Calle 1\",\"district\":\"Centro\",\"city\":\"Lima\",\"department\":\"Lima\",\"makeDefault\":true}"))
                .andExpect(status().isCreated());
        return addresses.findByUser_IdAndDefaultAddressTrueAndActiveTrue(userId).orElseThrow().getId();
    }
    private Long checkout(String coupon) throws Exception {
        addProduct(); Long addressId = address(); String token = UUID.randomUUID().toString();
        String body = "{\"addressId\":" + addressId + ",\"checkoutToken\":\"" + token + "\",\"couponCode\":\"" + coupon + "\"}";
        mvc.perform(post("/api/orders").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(post("/api/orders").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        return orders.findByCheckoutToken(token).orElseThrow().getId();
    }

    @Test
    void clientPagesCartAddressesAndWishlistWork() throws Exception {
        for (String path : new String[]{"/account", "/addresses", "/wishlist", "/notifications", "/products/" + productId, "/catalog?q=aur"}) {
            mvc.perform(get(path).cookie(buyer)).andExpect(status().isOk());
        }
        addProduct();
        Long itemId = Long.valueOf(mvc.perform(get("/api/cart").cookie(buyer)).andReturn().getResponse()
                .getContentAsString().replaceAll(".*\"items\":\\[\\{\"id\":(\\d+).*", "$1"));
        mvc.perform(post("/cart/items/" + itemId).cookie(buyer).with(csrf()).param("quantity", "3"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(put("/api/cart/items/" + itemId).cookie(other).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":2}")).andExpect(status().isNotFound());
        mvc.perform(get("/api/cart").cookie(buyer)).andExpect(jsonPath("$.items[0].quantity").value(3));
        Long id = address();
        mvc.perform(get("/addresses/" + id + "/edit").cookie(buyer)).andExpect(status().isOk());
        mvc.perform(get("/addresses/" + id + "/edit").cookie(other)).andExpect(status().isNotFound());
        mvc.perform(post("/wishlist/" + productId).cookie(buyer).with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/wishlist").cookie(buyer)).andExpect(jsonPath("$[0].id").value(productId));
        mvc.perform(get("/wishlist").cookie(buyer)).andExpect(status().isOk());
        mvc.perform(delete("/api/wishlist/" + productId).cookie(buyer).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/addresses/" + id).cookie(other).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/addresses/" + id).cookie(buyer).with(csrf())).andExpect(status().isNoContent());
    }

    @Test
    void couponPaymentReviewAndShipmentReachCustomer() throws Exception {
        String code = "SAVE" + suffix;
        mvc.perform(post("/api/admin/coupons").cookie(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + code + "\",\"discountType\":\"PERCENTAGE\",\"discountValue\":10,\"usageLimit\":1,\"expiresAt\":\"2099-01-01T00:00:00\"}"))
                .andExpect(status().isOk());
        BigDecimal price = products.findById(productId).orElseThrow().getPrice();
        Long orderId = checkout(code);
        var order = orders.findById(orderId).orElseThrow();
        assertEquals(0, price.multiply(new BigDecimal("0.90")).compareTo(order.getTotal()));
        assertEquals(1, coupons.findByCode(code).orElseThrow().getUsageCount());
        mvc.perform(get("/api/orders/" + orderId).cookie(other)).andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/" + orderId + "/demo-payment").cookie(buyer).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/orders/" + orderId + "/demo-payment").cookie(buyer).with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/api/orders/" + orderId + "/cancel").cookie(buyer).with(csrf())).andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/reviews").cookie(buyer).with(csrf()).param("productId", productId.toString()).param("rating", "5").param("comment", "Muy bueno"))
                .andExpect(status().is3xxRedirection());
        Long reviewId = reviews.findByUser_IdAndProduct_Id(userId, productId).orElseThrow().getId();
        mvc.perform(post("/api/admin/reviews/" + reviewId + "/approval").cookie(admin).with(csrf()).param("approved", "true")).andExpect(status().isOk());
        mvc.perform(get("/products/" + productId).cookie(buyer)).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("Muy bueno")));
        mvc.perform(post("/api/admin/shipments").cookie(admin).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"orderId\":" + orderId + ",\"trackingNumber\":\"T" + suffix + "\",\"deliveryAddress\":\"Calle 1\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/orders/" + orderId).cookie(buyer)).andExpect(status().isOk()).andExpect(content().string(org.hamcrest.Matchers.containsString("T" + suffix)));
        mvc.perform(get("/api/orders/" + orderId + "/shipment").cookie(other)).andExpect(status().isForbidden());
        assertEquals(2, notifications.findByUser_IdOrderByCreatedAtDesc(userId, org.springframework.data.domain.PageRequest.of(0, 20)).getTotalElements());
        Long notificationId = notifications.findByUser_IdAndReadFalseOrderByCreatedAtDesc(userId).getFirst().getId();
        mvc.perform(post("/api/notifications/" + notificationId + "/read").cookie(other).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(post("/notifications/" + notificationId + "/read").cookie(buyer).with(csrf())).andExpect(status().is3xxRedirection());
    }

    @Test
    void cancellationRestoresStockExactlyOnce() throws Exception {
        int stock = products.findById(productId).orElseThrow().getStock();
        Long id = checkout("");
        assertEquals(stock - 1, products.findById(productId).orElseThrow().getStock());
        mvc.perform(post("/api/orders/" + id + "/cancel").cookie(other).with(csrf())).andExpect(status().isForbidden());
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/orders/" + id + "/cancel").cookie(buyer).with(csrf())).andExpect(status().is3xxRedirection());
        }
        assertEquals(stock, products.findById(productId).orElseThrow().getStock());
        assertEquals(CustomerOrder.OrderStatus.CANCELLED, orders.findById(id).orElseThrow().getStatus());
        mvc.perform(post("/api/orders/" + id + "/demo-payment").cookie(buyer).with(csrf())).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void passwordAndEmailChangesRequireNewLogin() throws Exception {
        mvc.perform(post("/account").cookie(buyer).with(csrf()).param("fullName", "").param("email", "bad"))
                .andExpect(status().isOk());
        mvc.perform(post("/account/password").cookie(buyer).with(csrf()).param("currentPassword", "bad").param("newPassword", "weak"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/me/password").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"wrong\",\"newPassword\":\"NewSecurePass123!\"}")).andExpect(status().isBadRequest());
        mvc.perform(put("/api/me/password").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\":\"SecurePass123!\",\"newPassword\":\"NewSecurePass123!\"}")).andExpect(status().isNoContent());
        mvc.perform(get("/api/me").cookie(buyer)).andExpect(status().isUnauthorized());
        buyer = login(email, "NewSecurePass123!");
        String newEmail = "changed" + suffix + "@example.com";
        mvc.perform(post("/account").cookie(buyer).with(csrf()).param("fullName", "Nuevo nombre").param("email", newEmail))
                .andExpect(redirectedUrl("/login?updated"));
        mvc.perform(get("/api/me").cookie(buyer)).andExpect(status().isUnauthorized());
        login(newEmail, "NewSecurePass123!");
    }

    @Test
    void adminDisablingInvalidatesExistingClientSession() throws Exception {
        mvc.perform(post("/api/admin/users/" + userId + "/disable").cookie(admin).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/me").cookie(buyer)).andExpect(status().isUnauthorized());
        mvc.perform(get("/account").cookie(buyer)).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/api/admin/users/" + userId + "/enable").cookie(admin).with(csrf())).andExpect(status().isOk());
        buyer = login(email, "SecurePass123!");
        mvc.perform(post("/api/admin/users/" + userId + "/promote").cookie(admin).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/admin/products").cookie(buyer)).andExpect(status().isOk());
    }

    @Test
    void apiAuthenticationCsrfAndValidationAreEnforced() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        mvc.perform(get("/api/csrf")).andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/products").cookie(buyer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/cart/items").cookie(buyer).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/cart/items").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/cart/items").cookie(buyer).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/bad")).andExpect(status().isBadRequest());
        mvc.perform(get("/missing-route").cookie(buyer)).andExpect(status().isNotFound());
        for (String path : new String[]{"products", "categories", "orders", "shipments", "coupons", "users", "reviews", "payments", "notifications", "audit"}) {
            mvc.perform(get("/api/admin/" + path).cookie(admin)).andExpect(status().isOk());
        }
    }
}
