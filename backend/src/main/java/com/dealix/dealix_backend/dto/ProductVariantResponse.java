package com.dealix.dealix_backend.dto;

import java.time.LocalDateTime;

public record ProductVariantResponse(
        Long id,
        Long productId,
        String variantKey,
        Integer storageGb,
        Integer ramGb,
        String color,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
