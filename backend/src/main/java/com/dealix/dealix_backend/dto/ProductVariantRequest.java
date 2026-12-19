package com.dealix.dealix_backend.dto;

public record ProductVariantRequest(
        String variantKey,
        Integer storageGb,
        Integer ramGb,
        String color
) {
}
