
package com.dealix.dealix_backend.controller;

import com.dealix.dealix_backend.dto.response.PriceComparisonResponse;
import com.dealix.dealix_backend.service.PriceComparisonService;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
public class PriceComparisonController {

    private final PriceComparisonService comparisonService;

    public PriceComparisonController(
            PriceComparisonService comparisonService
    ) {
        this.comparisonService = comparisonService;
    }

    @GetMapping("/{productId}/price-comparison")
    public PriceComparisonResponse comparePrices(
            @PathVariable Long productId,
            @RequestParam Long variantId
    ) {
        return comparisonService.comparePrices(productId, variantId);
    }
}
