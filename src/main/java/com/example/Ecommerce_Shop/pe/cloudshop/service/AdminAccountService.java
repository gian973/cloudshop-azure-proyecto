package com.example.Ecommerce_Shop.pe.cloudshop.service;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.security.CurrentUser;

@Service
@Transactional
@PreAuthorize("hasRole('ADMIN')")
public class AdminAccountService {
    private final UserService users;
    private final UserRepository repository;
    private final CurrentUser current;
    public AdminAccountService(UserService users, UserRepository repository, CurrentUser current) {
        this.users = users; this.repository = repository; this.current = current;
    }
    public void promote(Long id, Authentication auth) {
        if (current.require(auth).getId().equals(id)) throw new BusinessException("No puedes cambiar tu propio rol");
        if (!get(id).isEnabled()) throw new BusinessException("Habilita la cuenta antes de conceder el rol de administrador");
        users.changeRole(id, User.Role.ADMIN);
    }
    public void disable(Long id, Authentication auth) {
        if (current.require(auth).getId().equals(id) || get(id).getRole() == User.Role.ADMIN) {
            throw new BusinessException("No se puede deshabilitar un administrador desde este panel");
        }
        users.disableAccount(id);
    }
    public void enable(Long id) { users.enableAccount(id); }
    private User get(Long id) { return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Usuario", id)); }
}
