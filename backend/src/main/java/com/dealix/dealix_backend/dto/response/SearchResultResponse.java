package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.dto.ProductVariantResponse;

import java.util.List;

public record SearchResultResponse(
        ProductResponse product,
        List<ProductVariantResponse> variants
) {
}