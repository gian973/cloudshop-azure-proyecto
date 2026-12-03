package com.example.Ecommerce_Shop.pe.cloudshop.web;

import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.example.Ecommerce_Shop.pe.cloudshop.dto.request.*;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.*;
import com.example.Ecommerce_Shop.pe.cloudshop.security.CurrentUser;
import com.example.Ecommerce_Shop.pe.cloudshop.service.*;

@Controller
public class CustomerController {
    private final CurrentUser current;
    private final UserService users;
    private final AddressService addresses;
    private final WishlistService wishlist;
    private final ReviewService reviews;
    private final NotificationService notifications;
    private final ProductService products;
    private final CartItemService items;
    private final CustomerOrderService orders;

    public CustomerController(CurrentUser current, UserService users, AddressService addresses,
            WishlistService wishlist, ReviewService reviews, NotificationService notifications,
            ProductService products, CartItemService items, CustomerOrderService orders) {
        this.current = current;
        this.users = users;
        this.addresses = addresses;
        this.wishlist = wishlist;
        this.reviews = reviews;
        this.notifications = notifications;
        this.products = products;
        this.items = items;
        this.orders = orders;
    }

    @GetMapping("/account")
    public String account(Authentication auth, Model model) {
        var user = current.require(auth);
        model.addAttribute("form", new UserUpdateRequest(user.getFullName(), user.getEmail()));
        model.addAttribute("passwordForm", new ChangePasswordRequest("", ""));
        return "account";
    }

    @PostMapping("/account")
    public String update(@Valid @ModelAttribute("form") UserUpdateRequest form, BindingResult errors,
            Authentication auth, Model model, HttpServletRequest request, HttpServletResponse response) {
        model.addAttribute("passwordForm", new ChangePasswordRequest("", ""));
        if (errors.hasErrors()) return "account";
        var user = current.require(auth);
        boolean emailChanged = !user.getEmail().equalsIgnoreCase(form.email().trim());
        users.updateProfile(user.getId(), form.fullName(), form.email());
        if (emailChanged) {
            new SecurityContextLogoutHandler().logout(request, response, auth);
            return "redirect:/login?updated";
        }
        return "redirect:/account?saved";
    }

    @PostMapping("/account/password")
    public String password(@Valid @ModelAttribute("passwordForm") ChangePasswordRequest form,
            BindingResult errors, Authentication auth, Model model,
            HttpServletRequest request, HttpServletResponse response) {
        var user = current.require(auth);
        model.addAttribute("form", new UserUpdateRequest(user.getFullName(), user.getEmail()));
        if (errors.hasErrors()) return "account";
        users.changePassword(user.getId(), form.currentPassword(), form.newPassword());
        new SecurityContextLogoutHandler().logout(request, response, auth);
        return "redirect:/login?updated";
    }

    @GetMapping("/addresses")
    public String addresses(Authentication auth, Model model) {
        model.addAttribute("addresses", addresses.findByUser(current.require(auth).getId()));
        return "addresses";
    }

    @GetMapping("/addresses/{id}/edit")
    public String addressEdit(@PathVariable Long id, Authentication auth, Model model) {
        var address = addresses.findByUser(current.require(auth).getId()).stream()
                .filter(a -> a.getId().equals(id)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Dirección", id));
        model.addAttribute("addressId", id);
        model.addAttribute("form", new AddressCreateRequest(address.getAlias(), address.getStreet(),
                address.getDistrict(), address.getCity(), address.getDepartment(), address.getPostalCode(),
                address.getReference(), address.isDefaultAddress()));
        return "address";
    }

    @PostMapping("/addresses/{id}")
    public String addressUpdate(@PathVariable Long id, @Valid @ModelAttribute("form") AddressCreateRequest form,
            BindingResult errors, Authentication auth, Model model) {
        model.addAttribute("addressId", id);
        if (errors.hasErrors()) return "address";
        Long userId = current.require(auth).getId();
        addresses.update(userId, id, form.alias(), form.street(), form.district(), form.city(),
                form.department(), form.postalCode(), form.reference());
        if (form.makeDefault()) addresses.setDefault(userId, id);
        return "redirect:/addresses";
    }

    @PostMapping("/addresses/{id}/default")
    public String addressDefault(@PathVariable Long id, Authentication auth) {
        addresses.setDefault(current.require(auth).getId(), id);
        return "redirect:/addresses";
    }

    @PostMapping("/addresses/{id}/delete")
    public String addressDelete(@PathVariable Long id, Authentication auth) {
        addresses.deactivate(current.require(auth).getId(), id);
        return "redirect:/addresses";
    }

    @GetMapping("/wishlist")
    public String wishlist(Authentication auth, Model model) {
        model.addAttribute("products", wishlist.findProducts(current.require(auth).getId()));
        return "wishlist";
    }

    @PostMapping("/wishlist/{id}")
    public String wishlistAdd(@PathVariable Long id, Authentication auth) {
        wishlist.addProduct(current.require(auth).getId(), id);
        return "redirect:/wishlist";
    }

    @PostMapping("/wishlist/{id}/delete")
    public String wishlistDelete(@PathVariable Long id, Authentication auth) {
        wishlist.removeProduct(current.require(auth).getId(), id);
        return "redirect:/wishlist";
    }

    @GetMapping("/products/{id}")
    public String product(@PathVariable Long id, Model model) {
        var product = products.findById(id);
        if (!product.isActive() || !product.getCategory().isActive()) {
            throw new ResourceNotFoundException("Producto", id);
        }
        model.addAttribute("product", product);
        model.addAttribute("reviews", reviews.findByProduct(id, PageRequest.of(0, 20)));
        model.addAttribute("rating", reviews.averageRating(id).orElse(null));
        return "product";
    }

    @PostMapping("/reviews")
    public String review(@Valid @ModelAttribute ReviewCreateRequest form, BindingResult errors,
            Authentication auth) {
        if (errors.hasErrors()) throw new IllegalArgumentException("Revisa la puntuación y el comentario (máximo 1000 caracteres)");
        reviews.create(current.require(auth).getId(), form.productId(), form.rating(), form.comment());
        return "redirect:/products/" + form.productId() + "?reviewed";
    }

    @PostMapping("/cart/items/{id}")
    public String quantity(@PathVariable Long id, @Valid @ModelAttribute UpdateCartItemRequest form,
            BindingResult errors, Authentication auth) {
        if (errors.hasErrors()) throw new IllegalArgumentException("La cantidad debe estar entre 1 y 100");
        items.updateQuantity(current.require(auth).getId(), id, form.quantity());
        return "redirect:/cart";
    }

    @PostMapping("/orders/{id}/cancel")
    public String cancel(@PathVariable Long id, Authentication auth) {
        current.require(auth);
        orders.cancel(id);
        return "redirect:/orders/" + id;
    }

    @GetMapping("/notifications")
    public String notifications(@RequestParam(defaultValue = "0") int page, Authentication auth, Model model) {
        model.addAttribute("items", notifications.findByUser(current.require(auth).getId(),
                PageRequest.of(Math.max(0, Math.min(page, 10000)), 20)));
        return "notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String read(@PathVariable Long id, Authentication auth) {
        notifications.markRead(current.require(auth).getId(), id);
        return "redirect:/notifications";
    }

    @ExceptionHandler({BusinessException.class, DuplicateResourceException.class,
            ResourceNotFoundException.class, IllegalArgumentException.class, InsufficientStockException.class})
    public String error(RuntimeException exception, Model model, HttpServletResponse response) {
        response.setStatus(exception instanceof ResourceNotFoundException ? 404 : 400);
        model.addAttribute("message", exception.getMessage());
        return "error";
    }
}
