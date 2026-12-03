package com.example.Ecommerce_Shop.pe.cloudshop.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import com.example.Ecommerce_Shop.pe.cloudshop.EcommerceShopApplication;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Payment;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CustomerOrderRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.PaymentRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;

@SpringBootTest(classes = EcommerceShopApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PurchaseFlowTests {

    @Autowired MockMvc mvc;
    @Autowired ProductRepository products;
    @Autowired CustomerOrderRepository orders;
    @Autowired PaymentRepository payments;

    @Test
    void browserPurchaseIsOwnedAndIdempotent() throws Exception {
        String suffix = Long.toString(System.nanoTime());
        String email = "buyer" + suffix + "@example.com";
        String other = "other" + suffix + "@example.com";
        register(email);
        register(other);
        Cookie[] buyerCookies = login(email);
        Cookie[] otherCookies = login(other);
        long productId = products.findBySku("DEMO-AUR-001").orElseThrow().getId();
        int originalStock = products.findById(productId).orElseThrow().getStock();

        mvc.perform(get("/catalog")).andExpect(status().isOk());
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/cart").cookie(buyerCookies)).andExpect(status().isOk());
        mvc.perform(post("/cart/items").cookie(buyerCookies)
                .param("productId", Long.toString(productId)).param("quantity", "2"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/cart/items").cookie(buyerCookies).with(csrf())
                .param("productId", Long.toString(productId)).param("quantity", "2"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/addresses/new").cookie(buyerCookies)).andExpect(status().isOk());
        mvc.perform(post("/addresses").cookie(buyerCookies).with(csrf())
                .param("alias", "Casa").param("street", "Calle Demo 1")
                .param("district", "Miraflores").param("city", "Lima")
                .param("department", "Lima").param("makeDefault", "true"))
                .andExpect(status().is3xxRedirection());

        String checkoutHtml = mvc.perform(get("/checkout").cookie(buyerCookies))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = capture(checkoutHtml, "name=\"checkoutToken\" value=\"([^\"]+)\"");
        String addressId = capture(checkoutHtml, "<option value=\"([0-9]+)\"");
        String redirect = mvc.perform(post("/checkout").cookie(buyerCookies).with(csrf())
                .param("addressId", addressId).param("checkoutToken", token))
                .andExpect(status().is3xxRedirection()).andReturn().getResponse().getRedirectedUrl();
        long orderId = Long.parseLong(redirect.substring(redirect.lastIndexOf('/') + 1));
        assertEquals(originalStock - 2, products.findById(productId).orElseThrow().getStock());
        assertEquals(redirect, mvc.perform(post("/checkout").cookie(buyerCookies).with(csrf())
                .param("addressId", addressId).param("checkoutToken", token))
                .andReturn().getResponse().getRedirectedUrl());
        assertEquals(originalStock - 2, products.findById(productId).orElseThrow().getStock());

        mvc.perform(get("/orders/" + orderId).cookie(otherCookies)).andExpect(status().isForbidden());
        mvc.perform(post("/orders/" + orderId + "/demo-payment").cookie(buyerCookies).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mvc.perform(post("/orders/" + orderId + "/demo-payment").cookie(buyerCookies).with(csrf()))
                .andExpect(status().is3xxRedirection());
        CustomerOrder order = orders.findById(orderId).orElseThrow();
        assertEquals(CustomerOrder.OrderStatus.PAID, order.getStatus());
        assertEquals(1, payments.findByOrder_IdOrderByCreatedAtDesc(orderId).size());
        assertEquals(Payment.PaymentStatus.SUCCEEDED,
                payments.findByOrder_IdOrderByCreatedAtDesc(orderId).getFirst().getStatus());
        assertEquals(originalStock - 2, products.findById(productId).orElseThrow().getStock());
        String orderHtml = mvc.perform(get("/orders/" + orderId).cookie(buyerCookies))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(orderHtml.contains("Pagado"));
        mvc.perform(get("/orders").cookie(buyerCookies)).andExpect(status().isOk());
    }

    private void register(String email) throws Exception {
        mvc.perform(post("/register").with(csrf()).param("fullName", "Cliente Demo")
                .param("email", email).param("password", "SecurePass123!"))
                .andExpect(status().is3xxRedirection());
    }

    private Cookie[] login(String email) throws Exception {
        var result = mvc.perform(post("/login").with(csrf())
                .param("email", email).param("password", "SecurePass123!"))
                .andExpect(status().is3xxRedirection()).andReturn();
        return result.getResponse().getCookies();
    }

    private String capture(String content, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(content);
        assertTrue(matcher.find(), "No se encontró el campo esperado en la página");
        return matcher.group(1);
    }
}
