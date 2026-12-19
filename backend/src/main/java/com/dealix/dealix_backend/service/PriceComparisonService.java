
package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.response.PriceComparisonResponse;

public interface PriceComparisonService {

    PriceComparisonResponse comparePrices(Long productId, Long variantId);
}
