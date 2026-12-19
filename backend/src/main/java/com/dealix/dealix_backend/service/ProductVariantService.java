package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.ProductVariantRequest;
import com.dealix.dealix_backend.dto.ProductVariantResponse;
import com.dealix.dealix_backend.entity.ProductVariant;
import com.dealix.dealix_backend.repository.ProductVariantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductVariantService {

    private final ProductVariantRepository variantRepository;

    public ProductVariantService(ProductVariantRepository variantRepository) {
        this.variantRepository = variantRepository;
    }

    @Transactional
    public ProductVariantResponse createVariant(Long productId, ProductVariantRequest request) {

        if (variantRepository.existsByProductIdAndVariantKey(
                productId, request.variantKey())) {
            throw new IllegalArgumentException("This variant already exists for this product.");
        }

        ProductVariant variant = new ProductVariant(
                productId,
                request.variantKey(),
                request.storageGb(),
                request.ramGb(),
                request.color()
        );

        return toResponse(variantRepository.save(variant));
    }

    @Transactional(readOnly = true)
    public List<ProductVariantResponse> getVariants(Long productId) {

        return variantRepository
                .findAllByProductIdAndStatusOrderByStorageGbAsc(productId, "ACTIVE")
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductVariantResponse getVariant(Long productId, Long variantId) {

        ProductVariant variant = variantRepository
                .findByIdAndProductIdAndStatus(variantId, productId, "ACTIVE")
                .orElseThrow(() ->
                        new IllegalArgumentException("Product variant not found."));

        return toResponse(variant);
    }

    @Transactional
    public ProductVariantResponse updateVariant(
            Long productId,
            Long variantId,
            ProductVariantRequest request
    ) {
        ProductVariant variant = variantRepository
                .findByIdAndProductIdAndStatus(variantId, productId, "ACTIVE")
                .orElseThrow(() ->
                        new IllegalArgumentException("Product variant not found."));

        if (!variant.getVariantKey().equals(request.variantKey())
                && variantRepository.existsByProductIdAndVariantKey(
                        productId, request.variantKey())) {
            throw new IllegalArgumentException("This variant key already exists.");
        }

        variant.updateDetails(
                request.variantKey(),
                request.storageGb(),
                request.ramGb(),
                request.color()
        );

        return toResponse(variantRepository.save(variant));
    }

    @Transactional
    public void deactivateVariant(Long productId, Long variantId) {

        ProductVariant variant = variantRepository
                .findByIdAndProductIdAndStatus(variantId, productId, "ACTIVE")
                .orElseThrow(() ->
                        new IllegalArgumentException("Product variant not found."));

        variant.deactivate();
        variantRepository.save(variant);
    }

    private ProductVariantResponse toResponse(ProductVariant variant) {
        return new ProductVariantResponse(
                variant.getId(),
                variant.getProductId(),
                variant.getVariantKey(),
                variant.getStorageGb(),
                variant.getRamGb(),
                variant.getColor(),
                variant.getStatus(),
                variant.getCreatedAt(),
                variant.getUpdatedAt()
        );
    }
}
