
package com.dealix.dealix_backend.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record PriceComparisonResponse(
        Long productId,
        String productName,
        String currency,
        BigDecimal lowestTotalPrice,
        List<OfferComparisonItem> offers
) {

    public record OfferComparisonItem(
            Integer rank,
            Long offerId,
            Long storeId,
            String storeName,
            String listingTitle,
            String sellerName,
            String listingUrl,
            BigDecimal price,
            BigDecimal shippingCost,
            BigDecimal totalPrice,
            String currency,
            String availability
    ) {
    }
}
