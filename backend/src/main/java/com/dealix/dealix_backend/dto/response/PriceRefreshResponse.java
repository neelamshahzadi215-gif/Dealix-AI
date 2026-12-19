
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.service.scraping.SearchOrchestrator;

import java.util.List;

public record PriceRefreshResponse(

        Long productId,

        String productName,

        String status,

        Integer totalMatchedOffers,

        Integer totalSavedOffers,

        List<StoreRefreshItem> stores,

        PriceComparisonResponse priceComparison

) {

    public record StoreRefreshItem(

            String storeCode,

            String status,

            Long durationMs,

            Integer matchedOffersCount,

            Integer savedOffersCount,

            String errorMessage

    ) {
    }

    public static PriceRefreshResponse from(
            SearchOrchestrator.RefreshResult result,
            PriceComparisonResponse comparison
    ) {

        List<StoreRefreshItem> storeItems =
                result.storeResults().stream()
                        .map(store -> new StoreRefreshItem(
                                store.storeCode(),
                                store.status(),
                                store.durationMs(),
                                store.matchedOffersCount(),
                                store.savedOffersCount(),
                                store.errorMessage()
                        ))
                        .toList();

        int matchedCount = storeItems.stream()
                .mapToInt(StoreRefreshItem::matchedOffersCount)
                .sum();

        int savedCount = storeItems.stream()
                .mapToInt(StoreRefreshItem::savedOffersCount)
                .sum();

        String overallStatus = determineStatus(storeItems);

        return new PriceRefreshResponse(
                result.productId(),
                result.productName(),
                overallStatus,
                matchedCount,
                savedCount,
                storeItems,
                comparison
        );
    }

    private static String determineStatus(
            List<StoreRefreshItem> stores
    ) {

        if (stores.isEmpty()) {
            return "NO_ENABLED_SCRAPERS";
        }

        boolean hasSuccess = stores.stream()
                .anyMatch(store ->
                        "SUCCESS".equals(store.status())
                );

        boolean hasFailure = stores.stream()
                .anyMatch(store ->
                        !"SUCCESS".equals(store.status())
                );

        if (hasSuccess && hasFailure) {
            return "PARTIAL_SUCCESS";
        }

        if (hasSuccess) {
            return "SUCCESS";
        }

        return "FAILED";
    }
}
