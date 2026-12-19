
package com.dealix.dealix_backend.dto.response;

import com.dealix.dealix_backend.service.scraping.SearchOrchestrator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PriceRefreshResponseTest {

    private PriceRefreshResponse createResponse(
            List<PriceRefreshResponse.StoreRefreshItem> stores
    ) {
        SearchOrchestrator.RefreshResult result =
                new SearchOrchestrator.RefreshResult(
                        4L,
                        "Samsung Galaxy S26",
                        List.of(),
                        stores.stream()
                                .map(store ->
                                        new SearchOrchestrator.StoreRefreshResult(
                                                store.storeCode(),
                                                store.status(),
                                                store.durationMs(),
                                                store.matchedOffersCount(),
                                                store.savedOffersCount(),
                                                store.errorMessage()
                                        )
                                ).toList()
                );

        return PriceRefreshResponse.from(result, null);
    }

    @Test
    void shouldReturnSuccessWhenAllStoresSucceed() {
        var response = createResponse(List.of(
                new PriceRefreshResponse.StoreRefreshItem(
                        "priceoye", "SUCCESS", 100L, 5, 5, null
                ),
                new PriceRefreshResponse.StoreRefreshItem(
                        "shophive", "SUCCESS", 120L, 3, 3, null
                )
        ));

        assertEquals("SUCCESS", response.status());
        assertEquals(8, response.totalMatchedOffers());
        assertEquals(8, response.totalSavedOffers());
    }

    @Test
    void shouldReturnPartialSuccessWhenSomeStoresFail() {
        var response = createResponse(List.of(
                new PriceRefreshResponse.StoreRefreshItem(
                        "priceoye", "SUCCESS", 100L, 5, 5, null
                ),
                new PriceRefreshResponse.StoreRefreshItem(
                        "shophive", "FAILED", 120L, 0, 0, "Request failed"
                )
        ));

        assertEquals("PARTIAL_SUCCESS", response.status());
    }

    @Test
    void shouldReturnFailedWhenAllStoresFail() {
        var response = createResponse(List.of(
                new PriceRefreshResponse.StoreRefreshItem(
                        "priceoye", "FAILED", 100L, 0, 0, "Request failed"
                ),
                new PriceRefreshResponse.StoreRefreshItem(
                        "shophive", "CIRCUIT_OPEN", 0L, 0, 0, "Circuit open"
                )
        ));

        assertEquals("FAILED", response.status());
    }

    @Test
    void shouldReturnNoEnabledScrapersWhenStoreListIsEmpty() {
        var response = createResponse(List.of());

        assertEquals("NO_ENABLED_SCRAPERS", response.status());
        assertEquals(0, response.totalMatchedOffers());
        assertEquals(0, response.totalSavedOffers());
    }
}
