package com.dealix.dealix_backend.repository;

import com.dealix.dealix_backend.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    List<ProductVariant> findAllByProductIdAndStatusOrderByStorageGbAsc(
            Long productId,
            String status
    );

    Optional<ProductVariant> findByIdAndProductIdAndStatus(
            Long id,
            Long productId,
            String status
    );

    Optional<ProductVariant> findByProductIdAndVariantKey(
            Long productId,
            String variantKey
    );

    boolean existsByProductIdAndVariantKey(
            Long productId,
            String variantKey
    );
}
