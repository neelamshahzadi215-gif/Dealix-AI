package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.ProductVariantRequest;
import com.dealix.dealix_backend.dto.ProductVariantResponse;
import com.dealix.dealix_backend.service.ProductVariantService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products/{productId}/variants")
public class ProductVariantController {

    private final ProductVariantService variantService;

    public ProductVariantController(ProductVariantService variantService) {
        this.variantService = variantService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductVariantResponse createVariant(
            @PathVariable Long productId,
            @RequestBody ProductVariantRequest request
    ) {
        return variantService.createVariant(productId, request);
    }

    @GetMapping
    public List<ProductVariantResponse> getVariants(
            @PathVariable Long productId
    ) {
        return variantService.getVariants(productId);
    }

    @GetMapping("/{variantId}")
    public ProductVariantResponse getVariant(
            @PathVariable Long productId,
            @PathVariable Long variantId
    ) {
        return variantService.getVariant(productId, variantId);
    }

    @PutMapping("/{variantId}")
    public ProductVariantResponse updateVariant(
            @PathVariable Long productId,
            @PathVariable Long variantId,
            @RequestBody ProductVariantRequest request
    ) {
        return variantService.updateVariant(productId, variantId, request);
    }

    @DeleteMapping("/{variantId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateVariant(
            @PathVariable Long productId,
            @PathVariable Long variantId
    ) {
        variantService.deactivateVariant(productId, variantId);
    }
}
