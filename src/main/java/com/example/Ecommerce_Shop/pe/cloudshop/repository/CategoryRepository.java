package com.example.Ecommerce_Shop.pe.cloudshop.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.Ecommerce_Shop.pe.cloudshop.model.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {
     // Buscar una categoría por su nombre.
    Optional<Category> findByNameIgnoreCase(String name);

    // Buscar una categoría por su slug.
    Optional<Category> findBySlug(String slug);

    // Verificar si el nombre ya existe.
    boolean existsByNameIgnoreCase(String name);

    // Verificar si el slug ya existe.
    boolean existsBySlug(String slug);

    // Listar categorías activas.
    List<Category> findByActiveTrueOrderByDisplayOrderAsc();

    // Listar todas las categorías ordenadas.
    List<Category> findAllByOrderByDisplayOrderAsc();

    Page<Category> findByActiveTrueOrderByDisplayOrderAsc(Pageable pageable);
}
