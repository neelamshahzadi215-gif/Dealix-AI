
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.Store;

import java.time.LocalDateTime;

public record StoreResponse(
        Long id,
        String name,
        String slug,
        String websiteUrl,
        String logoUrl,
        Boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static StoreResponse from(Store store) {
        return new StoreResponse(
                store.getId(),
                store.getName(),
                store.getSlug(),
                store.getWebsiteUrl(),
                store.getLogoUrl(),
                store.getIsActive(),
                store.getCreatedAt(),
                store.getUpdatedAt()
        );
    }
}
