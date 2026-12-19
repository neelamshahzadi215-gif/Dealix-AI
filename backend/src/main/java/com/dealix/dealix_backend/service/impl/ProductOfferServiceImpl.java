
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.request.ProductOfferRequest;
import com.dealix.dealix_backend.dto.response.ProductOfferResponse;
import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.Store;
import com.dealix.dealix_backend.entity.PriceHistory;

import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.repository.PriceHistoryRepository;

import com.dealix.dealix_backend.service.ProductOfferService;

import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@Transactional
public class ProductOfferServiceImpl implements ProductOfferService {

    private final ProductOfferRepository offerRepository;
    private final ProductRepository productRepository;
    private final StoreRepository storeRepository;
    private final PriceHistoryRepository historyRepository;
    private final EntityManager entityManager;

    public ProductOfferServiceImpl(
            ProductOfferRepository offerRepository,
            ProductRepository productRepository,
            StoreRepository storeRepository,
            PriceHistoryRepository historyRepository,
            EntityManager entityManager
    ) {
        this.offerRepository = offerRepository;
        this.productRepository = productRepository;
        this.storeRepository = storeRepository;
        this.historyRepository = historyRepository;
        this.entityManager = entityManager;
    }

    @Override
    public List<ProductOfferResponse> getAllOffers() {
        return offerRepository.findAllByStatusOrderByCreatedAtDesc("ACTIVE")
                .stream()
                .map(ProductOfferResponse::from)
                .toList();
    }

    @Override
    public List<ProductOfferResponse> getOffersByProduct(Long productId) {

        findActiveProduct(productId);

        return offerRepository
                .findAllByProductIdAndStatusOrderByPriceAsc(productId, "ACTIVE")
                .stream()
                .map(ProductOfferResponse::from)
                .toList();
    }

    @Override
    public ProductOfferResponse getOfferById(Long id) {
        return ProductOfferResponse.from(findActiveOffer(id));
    }

    @Override
    public ProductOfferResponse createOffer(ProductOfferRequest request) {

        validateProductAndStore(request.productId(), request.storeId());

        String externalId = normalizeExternalId(request.externalListingId());

        if (externalId != null &&
                offerRepository.existsByStoreIdAndExternalListingId(
                        request.storeId(), externalId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This external listing already exists for the store"
            );
        }

        ProductOffer offer = new ProductOffer(
                request.productId(),
                request.storeId(),
                externalId,
                request.listingTitle().trim(),
                request.sellerName(),
                request.listingUrl().trim(),
                request.price(),
                request.shippingCost(),
                normalizeCurrency(request.currency()),
                request.availability()
        );

        offerRepository.saveAndFlush(offer);
        entityManager.refresh(offer);

        // Save initial price history
        recordPriceHistory(offer);

        return ProductOfferResponse.from(offer);
    }

    @Override
    public ProductOfferResponse updateOffer(
            Long id,
            ProductOfferRequest request
    ) {

        ProductOffer offer = findActiveOffer(id);

        if (!offer.getProductId().equals(request.productId()) ||
                !offer.getStoreId().equals(request.storeId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Product and store cannot be changed for an existing offer"
            );
        }

        String externalId = normalizeExternalId(request.externalListingId());

        if (externalId != null &&
                offerRepository.existsByStoreIdAndExternalListingIdAndIdNot(
                        request.storeId(), externalId, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This external listing already exists for the store"
            );
        }

        // Save old price details before updating
        BigDecimal oldPrice = offer.getPrice();
        BigDecimal oldShippingCost = offer.getShippingCost();
        String oldCurrency = offer.getCurrency();

        String newCurrency = normalizeCurrency(request.currency());

        offer.updateDetails(
                request.listingTitle().trim(),
                request.sellerName(),
                request.listingUrl().trim(),
                request.price(),
                request.shippingCost(),
                newCurrency,
                request.availability()
        );

        offerRepository.saveAndFlush(offer);
        entityManager.refresh(offer);

        // Check whether price-related details changed
        boolean priceChanged =
                oldPrice.compareTo(offer.getPrice()) != 0 ||
                oldShippingCost.compareTo(offer.getShippingCost()) != 0 ||
                !Objects.equals(oldCurrency, offer.getCurrency());

        if (priceChanged) {
            recordPriceHistory(offer);
        }

        return ProductOfferResponse.from(offer);
    }

    @Override
    public void deleteOffer(Long id) {

        ProductOffer offer = findActiveOffer(id);

        offer.deactivate();

        offerRepository.save(offer);
    }

    private void recordPriceHistory(ProductOffer offer) {

        PriceHistory history = new PriceHistory(
                offer.getId(),
                offer.getPrice(),
                offer.getShippingCost(),
                offer.getCurrency()
        );

        historyRepository.save(history);
    }

    private ProductOffer findActiveOffer(Long id) {
        return offerRepository.findByIdAndStatus(id, "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product offer not found"
                ));
    }

    private Product findActiveProduct(Long productId) {
        return productRepository.findByIdAndStatus(productId, "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active product not found"
                ));
    }

    private Store findActiveStore(Long storeId) {
        return storeRepository.findByIdAndIsActiveTrue(storeId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active store not found"
                ));
    }

    private void validateProductAndStore(Long productId, Long storeId) {
        findActiveProduct(productId);
        findActiveStore(storeId);
    }

    private String normalizeCurrency(String currency) {
        return currency.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeExternalId(String externalId) {
        if (externalId == null || externalId.isBlank()) {
            return null;
        }
        return externalId.trim();
    }
}
