package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Category;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = "category")
    @Query("""
        SELECT p FROM Product p WHERE
        LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%'))
        OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :q, '%'))
        """)
    Page<Product> searchAdmin(@Param("q") String q, Pageable pageable);

    long countByStockLessThanEqualAndActiveTrue(Integer stock);

    @EntityGraph(attributePaths = "category")
    @Query("""
        SELECT p FROM Product p WHERE p.active = true AND p.category.active = true
        AND (:q IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', :q, '%')))
        AND (:categoryId IS NULL OR p.category.id = :categoryId)
        AND (:minPrice IS NULL OR p.price >= :minPrice)
        AND (:maxPrice IS NULL OR p.price <= :maxPrice)
        AND (:inStock = false OR p.stock > 0)
        """)
    Page<Product> filterCatalog(@Param("q") String q, @Param("categoryId") Long categoryId,
            @Param("minPrice") BigDecimal minPrice, @Param("maxPrice") BigDecimal maxPrice,
            @Param("inStock") boolean inStock, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Page<Product> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Product> findById(Long id);
    // Buscar un producto por su SKU.
    Optional<Product> findBySku(String sku);

    // Verificar si un SKU ya existe.
    boolean existsBySku(String sku);

    // Buscar productos por nombre.
    List<Product> findByNameContainingIgnoreCase(String name);

    @EntityGraph(attributePaths = "category")
    @Query("SELECT p FROM Product p WHERE p.active = true AND p.category.active = true AND LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))")
    Page<Product> findByNameContainingIgnoreCaseAndActiveTrue(
            @Param("name") String name,
            Pageable pageable
    );

    // Listar productos activos.
    List<Product> findByActiveTrue();

    @EntityGraph(attributePaths = "category")
    @Query("SELECT p FROM Product p WHERE p.active = true AND p.category.active = true")
    Page<Product> findByActiveTrue(Pageable pageable);

    // Buscar productos activos por categoría.
    List<Product> findByCategoryAndActiveTrue(Category category);

    @EntityGraph(attributePaths = "category")
    Page<Product> findByCategory_IdAndActiveTrue(Long categoryId, Pageable pageable);

    // Buscar productos dentro de un rango de precios.
    List<Product> findByPriceBetweenAndActiveTrue(
            BigDecimal minPrice,
            BigDecimal maxPrice
    );

    @EntityGraph(attributePaths = "category")
    Page<Product> findByPriceBetweenAndActiveTrue(
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "category")
    Page<Product> findByCategory_IdAndPriceBetweenAndActiveTrue(
            Long categoryId,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Pageable pageable
    );

    // Buscar productos con stock disponible.
    List<Product> findByStockGreaterThanAndActiveTrue(Integer stock);

    @EntityGraph(attributePaths = "category")
    Page<Product> findByStockGreaterThanAndActiveTrue(Integer stock, Pageable pageable);

    // Buscar productos por nombre y categoría.
    @Query("""
        SELECT p
        FROM Product p
        WHERE p.active = true
        AND LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))
        AND p.category.id = :categoryId
    """)
    List<Product> searchByNameAndCategory(
            @Param("name") String name,
            @Param("categoryId") Long categoryId
    );

    @EntityGraph(attributePaths = "category")
    @Query("""
        SELECT p
        FROM Product p
        WHERE p.active = true
        AND LOWER(p.name) LIKE LOWER(CONCAT('%', :name, '%'))
        AND p.category.id = :categoryId
    """)
    Page<Product> searchByNameAndCategory(
            @Param("name") String name,
            @Param("categoryId") Long categoryId,
            Pageable pageable
    );

    // Obtener productos con stock bajo.
    List<Product> findByStockLessThanEqualAndActiveTrue(Integer stock);

    Page<Product> findByStockLessThanEqualAndActiveTrue(
            Integer stock,
            Pageable pageable
    );
}
