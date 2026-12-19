package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.ProductVariantResponse;
import com.dealix.dealix_backend.dto.response.ExternalOfferResponse;
import com.dealix.dealix_backend.dto.response.ProductResponse;
import com.dealix.dealix_backend.dto.response.SearchResponse;
import com.dealix.dealix_backend.dto.response.SearchResultResponse;
import com.dealix.dealix_backend.dto.response.StoreSearchStatusResponse;
import com.dealix.dealix_backend.service.ProductService;
import com.dealix.dealix_backend.service.ProductVariantService;
import com.dealix.dealix_backend.service.SearchService;
import com.dealix.dealix_backend.service.scraping.RawOffer;
import com.dealix.dealix_backend.service.scraping.SearchOrchestrator;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SearchServiceImpl implements SearchService {

    private final ProductService productService;
    private final ProductVariantService variantService;
    private final SearchOrchestrator searchOrchestrator;

    public SearchServiceImpl(
            ProductService productService,
            ProductVariantService variantService,
            SearchOrchestrator searchOrchestrator
    ) {
        this.productService = productService;
        this.variantService = variantService;
        this.searchOrchestrator = searchOrchestrator;
    }

    @Override
    public SearchResponse search(String query) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search query is required");
        }

        String normalizedQuery = query.trim();

        List<ProductResponse> products =
                productService.searchProducts(normalizedQuery);

        if (!products.isEmpty()) {

            List<SearchResultResponse> catalogResults = products.stream()
                    .map(product -> {
                        List<ProductVariantResponse> variants =
                                variantService.getVariants(product.id());

                        return new SearchResultResponse(product, variants);
                    })
                    .toList();

            return new SearchResponse(
                    normalizedQuery,
                    false,
                    catalogResults,
                    List.of(),
                    List.of()
            );
        }

        SearchOrchestrator.GeneralSearchResult result =
                searchOrchestrator.searchByQuery(normalizedQuery);

        List<ExternalOfferResponse> externalOffers =
                result.matchedOffers().stream()
                        .map(this::toExternalOfferResponse)
                        .toList();

        List<StoreSearchStatusResponse> storeResults =
                result.storeResults().stream()
                        .map(store -> new StoreSearchStatusResponse(
                                store.storeCode(),
                                store.status(),
                                store.durationMs(),
                                store.matchedOffersCount(),
                                store.savedOffersCount(),
                                store.errorMessage()
                        ))
                        .toList();

        return new SearchResponse(
                normalizedQuery,
                true,
                List.of(),
                externalOffers,
                storeResults
        );
    }

    private ExternalOfferResponse toExternalOfferResponse(RawOffer offer) {

        return new ExternalOfferResponse(
                offer.externalListingId(),
                offer.listingTitle(),
                offer.sellerName(),
                offer.listingUrl(),
                offer.price(),
                offer.shippingCost(),
                offer.currency(),
                offer.availability(),
                offer.specifications()
        );
    }
}