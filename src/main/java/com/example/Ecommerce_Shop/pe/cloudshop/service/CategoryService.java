package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Category;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CategoryRepository;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Category create(String name, String slug, String description, String imageUrl) {
        name = requireText(name, "Nombre");
        slug = requireText(slug, "Slug");
        ensureUnique(name, slug, null);
        Category category = new Category();
        category.setName(name);
        category.setSlug(slug);
        category.setDescription(description);
        category.setImageUrl(imageUrl);
        return categoryRepository.save(category);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Category update(
            Long id,
            String name,
            String slug,
            String description,
            String imageUrl,
            Integer displayOrder
    ) {
        name = requireText(name, "Nombre");
        slug = requireText(slug, "Slug");
        Category category = getCategory(id);
        ensureUnique(name, slug, id);
        category.setName(name);
        category.setSlug(slug);
        category.setDescription(description);
        category.setImageUrl(imageUrl);
        if (displayOrder != null) {
            category.setDisplayOrder(displayOrder);
        }
        return categoryRepository.save(category);
    }

    @Transactional(readOnly = true)
    public Category findById(Long id) {
        return getCategory(id);
    }

    @Transactional(readOnly = true)
    public Optional<Category> findByName(String name) {
        return categoryRepository.findByNameIgnoreCase(name);
    }

    @Transactional(readOnly = true)
    public Optional<Category> findBySlug(String slug) {
        return categoryRepository.findBySlug(slug);
    }

    @Transactional(readOnly = true)
    public List<Category> findActive() {
        return categoryRepository.findByActiveTrueOrderByDisplayOrderAsc();
    }

    @Transactional(readOnly = true)
    public Page<Category> findActive(Pageable pageable) {
        return categoryRepository.findByActiveTrueOrderByDisplayOrderAsc(pageable);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Category setActive(Long id, boolean active) {
        Category category = getCategory(id);
        category.setActive(active);
        return categoryRepository.save(category);
    }

    private void ensureUnique(String name, String slug, Long currentId) {
        categoryRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new DuplicateResourceException("El nombre de categoría ya existe");
            }
        });
        categoryRepository.findBySlug(slug).ifPresent(existing -> {
            if (!existing.getId().equals(currentId)) {
                throw new DuplicateResourceException("El slug de categoría ya existe");
            }
        });
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría", id));
    }

    private String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " es obligatorio");
        }
        return value.trim();
    }
}
