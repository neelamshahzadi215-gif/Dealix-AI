package com.dealix.dealix_backend.dto.response;

import java.util.List;

public record SearchResponse(
        String query,
        boolean externalSearch,
        List<SearchResultResponse> catalogResults,
        List<ExternalOfferResponse> externalOffers,
        List<StoreSearchStatusResponse> storeResults
) {
}