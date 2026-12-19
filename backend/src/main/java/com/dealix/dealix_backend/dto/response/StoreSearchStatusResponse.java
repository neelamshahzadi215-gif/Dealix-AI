package com.dealix.dealix_backend.dto.response;

public record StoreSearchStatusResponse(
        String storeCode,
        String status,
        Long durationMs,
        Integer matchedOffersCount,
        Integer savedOffersCount,
        String errorMessage
) {
}