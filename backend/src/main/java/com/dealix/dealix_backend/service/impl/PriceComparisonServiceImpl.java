
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.response.PriceComparisonResponse;
import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.entity.ProductVariant;
import com.dealix.dealix_backend.entity.Store;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.ProductVariantRepository;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.service.PriceComparisonService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PriceComparisonServiceImpl implements PriceComparisonService {

    private final ProductRepository productRepository;
    private final ProductOfferRepository offerRepository;
    private final ProductVariantRepository variantRepository;
    private final StoreRepository storeRepository;

    public PriceComparisonServiceImpl(
            ProductRepository productRepository,
            ProductOfferRepository offerRepository,
            ProductVariantRepository variantRepository,
            StoreRepository storeRepository
    ) {
        this.productRepository = productRepository;
        this.offerRepository = offerRepository;
        this.variantRepository = variantRepository;
        this.storeRepository = storeRepository;
    }

    @Override
    public PriceComparisonResponse comparePrices(
            Long productId,
            Long variantId
    ) {

        Product product = productRepository
                .findByIdAndStatus(productId, "ACTIVE")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active product not found"
                ));

        // Verify that the selected variant belongs to this product
        ProductVariant variant = variantRepository
                .findByIdAndProductIdAndStatus(
                        variantId,
                        productId,
                        "ACTIVE"
                )
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Active product variant not found"
                ));

        // Fetch offers for this exact variant only
        List<ProductOffer> activeOffers = offerRepository
                .findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
                        productId,
                        variant.getId(),
                        "ACTIVE"
                );

        List<PriceComparisonResponse.OfferComparisonItem> items =
                new ArrayList<>();

        for (ProductOffer offer : activeOffers) {

            Store store = storeRepository
                    .findByIdAndIsActiveTrue(offer.getStoreId())
                    .orElse(null);

            // Ignore offers from inactive stores
            if (store == null) {
                continue;
            }

            BigDecimal totalPrice = offer.getPrice()
                    .add(offer.getShippingCost());

            items.add(
                    new PriceComparisonResponse.OfferComparisonItem(
                            0,
                            offer.getId(),
                            store.getId(),
                            store.getName(),
                            offer.getListingTitle(),
                            offer.getSellerName(),
                            offer.getListingUrl(),
                            offer.getPrice(),
                            offer.getShippingCost(),
                            totalPrice,
                            offer.getCurrency(),
                            offer.getAvailability()
                    )
            );
        }

        if (items.isEmpty()) {
            return new PriceComparisonResponse(
                    product.getId(),
                    product.getName(),
                    null,
                    null,
                    List.of()
            );
        }

        // Do not compare different currencies directly
        String currency = items.get(0).currency();

        boolean mixedCurrencies = items.stream()
                .anyMatch(item -> !currency.equals(item.currency()));

        if (mixedCurrencies) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Offers have different currencies and cannot be compared directly"
            );
        }

        // Cheapest total price first
        items.sort(
                Comparator.comparing(
                        PriceComparisonResponse.OfferComparisonItem::totalPrice
                )
        );

        List<PriceComparisonResponse.OfferComparisonItem> rankedOffers =
                new ArrayList<>();

        for (int i = 0; i < items.size(); i++) {

            var item = items.get(i);

            rankedOffers.add(
                    new PriceComparisonResponse.OfferComparisonItem(
                            i + 1,
                            item.offerId(),
                            item.storeId(),
                            item.storeName(),
                            item.listingTitle(),
                            item.sellerName(),
                            item.listingUrl(),
                            item.price(),
                            item.shippingCost(),
                            item.totalPrice(),
                            item.currency(),
                            item.availability()
                    )
            );
        }

        BigDecimal lowestTotalPrice =
                rankedOffers.get(0).totalPrice();

        return new PriceComparisonResponse(
                product.getId(),
                product.getName(),
                currency,
                lowestTotalPrice,
                rankedOffers
        );
    }
}
