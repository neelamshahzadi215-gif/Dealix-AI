
package com.dealix.dealix_backend.service;

import com.dealix.dealix_backend.dto.request.ProductOfferRequest;
import com.dealix.dealix_backend.dto.response.ProductOfferResponse;

import java.util.List;

public interface ProductOfferService {

    List<ProductOfferResponse> getAllOffers();

    List<ProductOfferResponse> getOffersByProduct(Long productId);

    ProductOfferResponse getOfferById(Long id);

    ProductOfferResponse createOffer(ProductOfferRequest request);

    ProductOfferResponse updateOffer(Long id, ProductOfferRequest request);

    void deleteOffer(Long id);
}
