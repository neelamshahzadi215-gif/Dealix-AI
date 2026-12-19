
package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.response.PriceComparisonResponse;
import com.dealix.dealix_backend.dto.response.PriceRefreshResponse;
import com.dealix.dealix_backend.service.PriceComparisonService;
import com.dealix.dealix_backend.service.scraping.SearchOrchestrator;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
public class PriceRefreshController {

    private final SearchOrchestrator searchOrchestrator;
    private final PriceComparisonService comparisonService;

    public PriceRefreshController(
            SearchOrchestrator searchOrchestrator,
            PriceComparisonService comparisonService
    ) {
        this.searchOrchestrator = searchOrchestrator;
        this.comparisonService = comparisonService;
    }

    @PostMapping("/{productId}/refresh-prices")
    public ResponseEntity<PriceRefreshResponse> refreshPrices(
            @PathVariable Long productId,
            @RequestParam Long variantId
    ) {

        SearchOrchestrator.RefreshResult refreshResult =
                searchOrchestrator.refreshProduct(
                        productId,
                        variantId
                );

        PriceComparisonResponse comparison =
                comparisonService.comparePrices(
                        productId,
                        variantId
                );

        PriceRefreshResponse response =
                PriceRefreshResponse.from(
                        refreshResult,
                        comparison
                );

        return ResponseEntity.ok(response);
    }
}
