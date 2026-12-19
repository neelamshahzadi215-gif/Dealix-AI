
package com.dealix.dealix_backend;

import com.dealix.dealix_backend.controller.PriceRefreshController;
import com.dealix.dealix_backend.dto.response.PriceRefreshResponse;
import com.dealix.dealix_backend.service.PriceComparisonService;
import com.dealix.dealix_backend.service.scraping.SearchOrchestrator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

class PriceRefreshControllerTest {

    private SearchOrchestrator searchOrchestrator;
    private PriceComparisonService comparisonService;
    private PriceRefreshController controller;

    @BeforeEach
    void setUp() {
        searchOrchestrator = mock(SearchOrchestrator.class);
        comparisonService = mock(PriceComparisonService.class);

        controller = new PriceRefreshController(
                searchOrchestrator,
                comparisonService
        );
    }

    @Test
    void shouldRefreshPricesAndReturnResponse() {

        SearchOrchestrator.StoreRefreshResult storeResult =
                new SearchOrchestrator.StoreRefreshResult(
                        "priceoye",
                        "SUCCESS",
                        150L,
                        5,
                        5,
                        null
                );

        SearchOrchestrator.RefreshResult refreshResult =
                new SearchOrchestrator.RefreshResult(
                        4L,
                        "Samsung Galaxy S26",
                        List.of(),
                        List.of(storeResult)
                );

        when(searchOrchestrator.refreshProduct(4L, 10L))
                .thenReturn(refreshResult);

        ResponseEntity<PriceRefreshResponse> response =
                controller.refreshPrices(4L, 10L);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());

        assertEquals(4L, response.getBody().productId());
        assertEquals("Samsung Galaxy S26", response.getBody().productName());
        assertEquals("SUCCESS", response.getBody().status());

        verify(searchOrchestrator, times(1))
                .refreshProduct(4L, 10L);

        verify(comparisonService, times(1))
                .comparePrices(4L, 10L);
    }
}
