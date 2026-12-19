
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.entity.ProductOffer;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductOfferResponse(
        Long id,
        Long productId,
        Long storeId,
        String externalListingId,
        String listingTitle,
        String sellerName,
        String listingUrl,
        BigDecimal price,
        BigDecimal shippingCost,
        String currency,
        String availability,
        String status,
        LocalDateTime firstSeenAt,
        LocalDateTime lastSeenAt,
        LocalDateTime lastCheckedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static ProductOfferResponse from(ProductOffer offer) {
        return new ProductOfferResponse(
                offer.getId(),
                offer.getProductId(),
                offer.getStoreId(),
                offer.getExternalListingId(),
                offer.getListingTitle(),
                offer.getSellerName(),
                offer.getListingUrl(),
                offer.getPrice(),
                offer.getShippingCost(),
                offer.getCurrency(),
                offer.getAvailability(),
                offer.getStatus(),
                offer.getFirstSeenAt(),
                offer.getLastSeenAt(),
                offer.getLastCheckedAt(),
                offer.getCreatedAt(),
                offer.getUpdatedAt()
        );
    }
}
