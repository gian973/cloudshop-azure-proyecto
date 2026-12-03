package com.example.Ecommerce_Shop.pe.cloudshop.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.Ecommerce_Shop.pe.cloudshop.exception.BusinessException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.DuplicateResourceException;
import com.example.Ecommerce_Shop.pe.cloudshop.exception.ResourceNotFoundException;
import com.example.Ecommerce_Shop.pe.cloudshop.model.CustomerOrder;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Product;
import com.example.Ecommerce_Shop.pe.cloudshop.model.Review;
import com.example.Ecommerce_Shop.pe.cloudshop.model.User;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.OrderDetailRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ProductRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.ReviewRepository;
import com.example.Ecommerce_Shop.pe.cloudshop.repository.UserRepository;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderDetailRepository orderDetailRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            UserRepository userRepository,
            ProductRepository productRepository,
            OrderDetailRepository orderDetailRepository
    ) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.orderDetailRepository = orderDetailRepository;
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN') or @userAccessPolicy.isOwner(#userId)")
    public Review create(
            Long userId,
            Long productId,
            int rating,
            String comment
    ) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("La valoración debe estar entre 1 y 5");
        }
        if (reviewRepository.existsByUser_IdAndProduct_Id(userId, productId)) {
            throw new DuplicateResourceException("El usuario ya valoró este producto");
        }
        boolean purchased = orderDetailRepository.existsByOrder_User_IdAndProduct_IdAndOrder_Status(
                userId,
                productId,
                CustomerOrder.OrderStatus.PAID
        );
        if (!purchased) {
            throw new BusinessException("Solo se puede reseñar un producto comprado y pagado");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario", userId));
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Producto", productId));
        Review review = new Review();
        review.setUser(user);
        review.setProduct(product);
        review.setRating(rating);
        review.setComment(comment);
        review.setVerifiedPurchase(true);
        review.setApproved(false);
        review.setActive(true);
        return reviewRepository.save(review);
    }

    @Transactional(readOnly = true)
    public Page<Review> findByProduct(Long productId, Pageable pageable) {
        return reviewRepository.findByProduct_IdAndApprovedTrueAndActiveTrueOrderByCreatedAtDesc(
                productId,
                pageable
        );
    }

    @Transactional(readOnly = true)
    public List<Review> findApprovedByProduct(Long productId) {
        return reviewRepository.findByProduct_IdAndApprovedTrueAndActiveTrueOrderByCreatedAtDesc(
                productId
        );
    }

    @Transactional(readOnly = true)
    public Optional<Double> averageRating(Long productId) {
        return reviewRepository.findAverageRatingByProductId(productId);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Review setApproved(Long reviewId, boolean approved) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Reseña", reviewId));
        review.setApproved(approved);
        return reviewRepository.save(review);
    }
}
