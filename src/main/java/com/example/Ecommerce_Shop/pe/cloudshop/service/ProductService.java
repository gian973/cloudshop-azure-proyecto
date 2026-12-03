package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.InsufficientStockException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Category;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.CategoryRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Product create(
            Long categoryId,
            String name,
            String description,
            String sku,
            BigDecimal price,
            int stock,
            String imageUrl
    ) {
        name = requireText(name, "Nombre");
        sku = requireText(sku, "SKU");
        if (productRepository.existsBySku(sku)) {
            throw new DuplicateResourceException("El SKU ya está registrado");
        }
        validatePriceAndStock(price, stock);
        Product product = new Product();
        product.setCategory(getCategory(categoryId));
        product.setName(name);
        product.setDescription(description);
        product.setSku(sku);
        product.setPrice(price);
        product.setStock(stock);
        product.setImageUrl(imageUrl);
        product.setActive(true);
        return productRepository.save(product);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Product update(
            Long id,
            Long categoryId,
            String name,
            String description,
            String sku,
            BigDecimal price,
            String imageUrl
    ) {
        name = requireText(name, "Nombre");
        sku = requireText(sku, "SKU");
        Product product = getProduct(id);
        if (!product.getSku().equalsIgnoreCase(sku) && productRepository.existsBySku(sku)) {
            throw new DuplicateResourceException("El SKU ya está registrado");
        }
        validatePriceAndStock(price, product.getStock());
        product.setCategory(getCategory(categoryId));
        product.setName(name);
        product.setDescription(description);
        product.setSku(sku);
        product.setPrice(price);
        product.setImageUrl(imageUrl);
        return productRepository.save(product);
    }

    @Transactional(readOnly = true)
    public Product findById(Long id) {
        return getProduct(id);
    }

    @Transactional(readOnly = true)
    public Optional<Product> findBySku(String sku) {
        return productRepository.findBySku(sku);
    }

    @Transactional(readOnly = true)
    public Page<Product> searchActive(String name, Pageable pageable) {
        return productRepository.findByNameContainingIgnoreCaseAndActiveTrue(name, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Product> findByCategory(Long categoryId, Pageable pageable) {
        return productRepository.findByCategory_IdAndActiveTrue(categoryId, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Product> findByPriceRange(
            BigDecimal minimum,
            BigDecimal maximum,
            Pageable pageable
    ) {
        if (minimum == null || maximum == null || minimum.compareTo(maximum) > 0) {
            throw new IllegalArgumentException("El rango de precios no es válido");
        }
        return productRepository.findByPriceBetweenAndActiveTrue(minimum, maximum, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Product> findCatalog(Pageable pageable) {
        return productRepository.findByActiveTrue(pageable);
    }

    @Transactional(readOnly = true)
    public Page<Product> filterCatalog(String q, Long categoryId, BigDecimal minPrice,
            BigDecimal maxPrice, boolean inStock, Pageable pageable) {
        if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0)
                || (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)) {
            throw new IllegalArgumentException("El rango de precios no es válido");
        }
        return productRepository.filterCatalog(q == null || q.isBlank() ? null : q.trim(),
                categoryId, minPrice, maxPrice, inStock, pageable);
    }

    @Transactional(readOnly = true)
    public Page<Product> findLowStock(int threshold, Pageable pageable) {
        if (threshold < 0) {
            throw new IllegalArgumentException("El umbral de inventario no puede ser negativo");
        }
        return productRepository.findByStockLessThanEqualAndActiveTrue(threshold, pageable);
    }

    @Transactional(readOnly = true)
    public boolean hasStock(Long productId, int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("La cantidad debe ser positiva");
        }
        Product product = getProduct(productId);
        return product.isActive() && product.getCategory().isActive() && product.getStock() >= quantity;
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Product adjustStock(Long productId, int change) {
        if (change == 0) {
            throw new IllegalArgumentException("El ajuste de stock no puede ser cero");
        }
        Product product = getProduct(productId);
        int updatedStock = Math.addExact(product.getStock(), change);
        if (updatedStock < 0) {
            throw new InsufficientStockException(product.getName());
        }
        product.setStock(updatedStock);
        return productRepository.save(product);
    }

    @Transactional
    void reserveStock(Product product, int quantity) {
        if (!product.isActive() || !product.getCategory().isActive() || quantity < 1 || product.getStock() < quantity) {
            throw new InsufficientStockException(product.getName());
        }
        product.setStock(product.getStock() - quantity);
        productRepository.save(product);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deactivate(Long id) {
        Product product = getProduct(id);
        product.setActive(false);
        productRepository.save(product);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void activate(Long id) {
        Product product = getProduct(id);
        if (!product.getCategory().isActive()) {
            throw new BusinessException("La categoría está inactiva");
        }
        product.setActive(true);
        productRepository.save(product);
    }

    private Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto", id));
    }

    private Category getCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría", id));
        if (!category.isActive()) {
            throw new BusinessException("La categoría está inactiva");
        }
        return category;
    }

    private void validatePriceAndStock(BigDecimal price, int stock) {
        if (price == null || price.signum() <= 0 || stock < 0) {
            throw new IllegalArgumentException("Precio o inventario inválido");
        }
    }

    private String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " es obligatorio");
        }
        return value.trim();
    }
}
