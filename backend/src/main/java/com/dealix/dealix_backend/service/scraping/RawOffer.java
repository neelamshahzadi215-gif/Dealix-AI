package com.dealix.dealix_backend.service.scraping;

import java.math.BigDecimal;
import java.util.Map;

public record RawOffer(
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

    public RawOffer(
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

    public RawOffer {
        specifications = specifications == null
                ? Map.of()
                : Map.copyOf(specifications);
    }
}