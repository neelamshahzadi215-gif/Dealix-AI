package com.dealix.dealix_backend.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record ExternalOfferResponse(
        String externalListingId,
        String listingTitle,
        String sellerName,
        String listingUrl,
        BigDecimal price,
        BigDecimal shippingCost,
        String currency,
        String availability,
        Map<String, String> specifications
) {

    public ExternalOfferResponse(
            String externalListingId,
            String listingTitle,
            String sellerName,
            String listingUrl,
            BigDecimal price,
            BigDecimal shippingCost,
            String currency,
            String availability
    ) {
        this(
                externalListingId,
                listingTitle,
                sellerName,
                listingUrl,
                price,
                shippingCost,
                currency,
                availability,
                Map.of()
        );
    }

    public ExternalOfferResponse {
        specifications = specifications == null
                ? Map.of()
                : Map.copyOf(specifications);
    }
}