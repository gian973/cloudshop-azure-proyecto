package com.example.Ecommerce_Shop.pe.cloudshop.web;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.test.context.TestSecurityContextHolder;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.example.Ecommerce_Shop.pe.cloudshop.EcommerceShopApplication;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Category;
import com.example.Ecommerce_Shop.pe.cloudshop.model.AuditLog;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Notification;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Review;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CategoryRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.AuditLogRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CouponRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.NotificationRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ReviewRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ShipmentRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.service.CustomerOrderService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.DemoPaymentService;
import com.example.Ecommerce_Shop.pe.cloudshop.service.UserService;

@SpringBootTest(classes = EcommerceShopApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminPanelTests {
    @Autowired MockMvc mvc;
    @Autowired CategoryRepository categories;
    @Autowired ProductRepository products;
    @Autowired CouponRepository coupons;
    @Autowired ReviewRepository reviewRepo;
    @Autowired NotificationRepository notificationRepo;
    @Autowired AuditLogRepository auditRepo;
    @Autowired UserRepository userRepo;
    @Autowired ShipmentRepository shipments;
    @Autowired CustomerOrderService orders;
    @Autowired DemoPaymentService payment;
    @Autowired UserService users;

    @org.junit.jupiter.api.BeforeEach
    void persistedPrincipals() {
        for (String email : List.of("panel-admin@example.com", "panel-client@example.com")) {
            if (userRepo.findByEmail(email).isEmpty()) {
                User user = new User();
                user.setFullName("Cuenta de pruebas");
                user.setEmail(email);
                user.setPassword("hash-de-prueba");
                user.setRole(email.contains("admin") ? User.Role.ADMIN : User.Role.CLIENTE);
                userRepo.save(user);
            }
        }
    }

    @Test
    @WithMockUser(username = "panel-admin@example.com", roles = "ADMIN")
    void adminPagesRenderAndCatalogChangesRequireCsrf() throws Exception {
        String[] pages = {"", "/products", "/products/new", "/categories", "/categories/new",
                "/orders", "/shipments", "/shipments/new", "/coupons", "/coupons/new",
                "/users", "/reviews", "/payments", "/notifications", "/audit"};
        for (String page : pages) {
            mvc.perform(get("/admin" + page)).andExpect(status().isOk());
        }
        String unique = Long.toString(System.nanoTime());
        mvc.perform(post("/admin/categories").param("name", "Admin " + unique)
                .param("slug", "admin-" + unique)).andExpect(status().isForbidden());
        mvc.perform(post("/admin/categories").with(csrf()).param("name", "Admin " + unique)
                .param("slug", "admin-" + unique)).andExpect(status().is3xxRedirection());
        long categoryId = categories.findBySlug("admin-" + unique).orElseThrow().getId();
        mvc.perform(get("/admin/categories/" + categoryId + "/edit")).andExpect(status().isOk());
        for (int index = 0; index < 21; index++) {
            Category extra = new Category();
            extra.setName("Categoría " + unique + " " + index);
            extra.setSlug("categoria-" + unique + "-" + index);
            categories.save(extra);
        }
        mvc.perform(get("/admin/categories?page=1")).andExpect(status().isOk());
        mvc.perform(post("/admin/products").with(csrf()).param("categoryId", Long.toString(categoryId))
                .param("name", "Producto admin").param("sku", "ADMIN-" + unique)
                .param("price", "12.50").param("stock", "3"))
                .andExpect(status().is3xxRedirection());
        long productId = products.findBySku("ADMIN-" + unique).orElseThrow().getId();
        mvc.perform(get("/admin/products/" + productId + "/edit")).andExpect(status().isOk());
        mvc.perform(post("/admin/products/" + productId + "/stock").with(csrf())
                .param("change", "2")).andExpect(status().is3xxRedirection());
        assertTrue(products.findById(productId).orElseThrow().getStock() == 5);
        mvc.perform(post("/admin/products/" + productId + "/deactivate").with(csrf()))
                .andExpect(status().is3xxRedirection());
        String searchHtml = mvc.perform(get("/admin/products").param("q", "ADMIN-" + unique))
                .andExpect(status().isOk()).andExpect(model().attribute("q", "ADMIN-" + unique))
                .andReturn().getResponse().getContentAsString();
        assertTrue(searchHtml.contains("Producto admin"));
        mvc.perform(post("/admin/products/" + productId + "/activate").with(csrf()))
                .andExpect(status().is3xxRedirection());

        String expires = LocalDateTime.now().plusDays(3).withSecond(0).withNano(0).toString();
        mvc.perform(post("/admin/coupons").with(csrf()).param("code", "ADMIN" + unique)
                .param("discountType", "PERCENTAGE").param("discountValue", "10")
                .param("usageLimit", "5").param("expiresAt", expires))
                .andExpect(status().is3xxRedirection());
        long couponId = coupons.findByCode("ADMIN" + unique).orElseThrow().getId();
        mvc.perform(get("/admin/coupons/" + couponId + "/edit")).andExpect(status().isOk());
        mvc.perform(post("/admin/coupons/" + couponId).with(csrf())
                .param("discountType", "PERCENTAGE").param("discountValue", "15")
                .param("usageLimit", "5").param("startsAt", LocalDateTime.now().minusDays(1).withSecond(0).withNano(0).toString())
                .param("expiresAt", expires)).andExpect(status().is3xxRedirection());
        assertTrue(coupons.findById(couponId).orElseThrow().getDiscountValue().intValue() == 15);

        long buyerId = users.register("Cliente de prueba", "adminbuyer" + unique + "@example.com", "Password123!").id();
        TestSecurityContextHolder.setAuthentication(new TestingAuthenticationToken("panel-admin@example.com", "password", "ROLE_ADMIN"));
        long orderId = orders.createOrder(buyerId, List.of(new CustomerOrderService.OrderLine(productId, 1))).getId();
        payment.confirm(orderId);
        String expectedOrderNumber = orders.findById(orderId).getOrderNumber();
        String dashboardHtml = mvc.perform(get("/admin")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(dashboardHtml.contains("Pedidos de la semana"));
        String datedOrders = mvc.perform(get("/admin/orders")
                .param("date", java.time.LocalDate.now().toString())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(datedOrders.contains(expectedOrderNumber));
        String emptyDate = mvc.perform(get("/admin/orders").param("date", "2000-01-01"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(emptyDate.contains("No hay pedidos."));
        mvc.perform(get("/admin/orders/" + orderId)).andExpect(status().isOk());
        mvc.perform(post("/admin/shipments").with(csrf()).param("orderId", Long.toString(orderId))
                .param("trackingNumber", "TRACK" + unique).param("deliveryAddress", "Calle de prueba 1"))
                .andExpect(status().is3xxRedirection());
        long shipmentId = shipments.findByOrder_Id(orderId).orElseThrow().getId();
        mvc.perform(get("/admin/shipments/" + shipmentId + "/edit")).andExpect(status().isOk());
        mvc.perform(post("/admin/shipments/" + shipmentId).with(csrf())
                .param("trackingNumber", "TRACK" + unique).param("deliveryAddress", "Calle de prueba 2"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/admin/shipments/" + shipmentId + "/status").with(csrf())
                .param("status", "READY_TO_SHIP")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/shipments")).andExpect(status().isOk());
        mvc.perform(get("/admin/payments")).andExpect(status().isOk());

        Review review = new Review();
        review.setUser(userRepo.findById(buyerId).orElseThrow());
        review.setProduct(products.findById(productId).orElseThrow());
        review.setRating(5);
        review.setComment("Excelente producto");
        long reviewId = reviewRepo.save(review).getId();
        mvc.perform(get("/admin/reviews")).andExpect(status().isOk());
        mvc.perform(post("/admin/reviews/" + reviewId + "/approval").with(csrf())
                .param("approved", "true")).andExpect(status().is3xxRedirection());

        Notification notification = new Notification();
        notification.setUser(userRepo.findById(buyerId).orElseThrow());
        notification.setTitle("Pedido confirmado");
        notification.setMessage("Tu pedido está pagado");
        notification.setType(Notification.NotificationType.PAYMENT_SUCCESS);
        notificationRepo.save(notification);
        mvc.perform(get("/admin/notifications")).andExpect(status().isOk());

        AuditLog audit = new AuditLog();
        audit.setUser(userRepo.findById(buyerId).orElseThrow());
        audit.setAction("ORDER_PAID");
        audit.setDescription("Pago confirmado");
        auditRepo.save(audit);
        mvc.perform(get("/admin/audit")).andExpect(status().isOk());

        User admin = new User();
        admin.setFullName("Administrador de prueba");
        admin.setEmail("admin" + unique + "@example.com");
        admin.setPassword("hash-de-prueba");
        admin.setRole(User.Role.ADMIN);
        userRepo.save(admin);
        mvc.perform(post("/admin/users/" + buyerId + "/disable").with(user(admin.getEmail()).roles("ADMIN"))
                .with(csrf())).andExpect(status().is3xxRedirection());
        assertTrue(!userRepo.findById(buyerId).orElseThrow().isEnabled());
        mvc.perform(post("/admin/users/" + buyerId + "/enable").with(user(admin.getEmail()).roles("ADMIN"))
                .with(csrf())).andExpect(status().is3xxRedirection());
        mvc.perform(post("/admin/users/" + buyerId + "/promote").with(user(admin.getEmail()).roles("ADMIN"))
                .with(csrf())).andExpect(status().is3xxRedirection());
        assertTrue(userRepo.findById(buyerId).orElseThrow().getRole() == User.Role.ADMIN);
    }

    @Test
    @WithMockUser(username = "panel-client@example.com", roles = "CLIENTE")
    void customerCannotAccessAdmin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/products")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/categories").with(csrf()).param("name", "No permitido")
                .param("slug", "no-permitido")).andExpect(status().isForbidden());
    }
}
