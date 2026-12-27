
package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.entity.PriceHistory;
import com.dealix.dealix_backend.entity.ProductVariant;
import com.dealix.dealix_backend.entity.Store;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.PriceHistoryRepository;
import com.dealix.dealix_backend.repository.ProductVariantRepository;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.service.matching.ProductMatcher;
import com.dealix.dealix_backend.util.UrlHashUtil;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

@Service
public class ScrapedOfferPersistenceService {

    private final ProductRepository productRepository;
    private final StoreRepository storeRepository;
    private final ProductOfferRepository productOfferRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final ProductVariantRepository productVariantRepository;
    private final ProductMatcher productMatcher;

    public ScrapedOfferPersistenceService(
            ProductRepository productRepository,
            StoreRepository storeRepository,
            ProductOfferRepository productOfferRepository,
            PriceHistoryRepository priceHistoryRepository,
            ProductVariantRepository productVariantRepository,
            ProductMatcher productMatcher
    ) {
        this.productRepository = productRepository;
        this.storeRepository = storeRepository;
        this.productOfferRepository = productOfferRepository;
        this.priceHistoryRepository = priceHistoryRepository;
        this.productVariantRepository = productVariantRepository;
        this.productMatcher = productMatcher;
    }

    /**
     * Existing general persistence method.
     * Its previous behaviour is preserved.
     */
    @Transactional
    public int saveOffers(
            Long productId,
            String storeSlug,
            List<RawOffer> rawOffers
    ) {
        if (rawOffers == null || rawOffers.isEmpty()) {
            return 0;
        }

        Product product = findActiveProduct(productId);
        Store store = findActiveStore(storeSlug);

        List<ProductVariant> activeVariants =
                productVariantRepository
                        .findAllByProductIdAndStatusOrderByStorageGbAsc(
                                productId, "ACTIVE"
                        );

        return persistOffers(
                product,
                store,
                activeVariants,
                rawOffers,
                null
        );
    }

    /**
     * Variant-specific persistence.
     * Only offers matching the exact selected variant are saved.
     */
    @Transactional
    public int saveOffersForVariant(
            Long productId,
            String storeSlug,
            Long variantId,
            List<RawOffer> rawOffers
    ) {
        if (variantId == null) {
            throw new IllegalArgumentException(
                    "Variant ID is required"
            );
        }

        if (rawOffers == null || rawOffers.isEmpty()) {
            return 0;
        }

        Product product = findActiveProduct(productId);
        Store store = findActiveStore(storeSlug);

        ProductVariant selectedVariant =
                productVariantRepository
                        .findByIdAndProductIdAndStatus(
                                variantId,
                                productId,
                                "ACTIVE"
                        )
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Active product variant not found"
                                )
                        );

        List<ProductVariant> activeVariants =
                productVariantRepository
                        .findAllByProductIdAndStatusOrderByStorageGbAsc(
                                productId, "ACTIVE"
                        );

        boolean selectedVariantIsActive = activeVariants.stream()
                .anyMatch(variant ->
                        Objects.equals(
                                variant.getId(),
                                selectedVariant.getId()
                        )
                );

        if (!selectedVariantIsActive) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Active product variant not found"
            );
        }

        return persistOffers(
                product,
                store,
                activeVariants,
                rawOffers,
                variantId
        );
    }

    private int persistOffers(
            Product product,
            Store store,
            List<ProductVariant> activeVariants,
            List<RawOffer> rawOffers,
            Long requiredVariantId
    ) {
        int savedCount = 0;

        for (RawOffer rawOffer : rawOffers) {

            if (!isValidOffer(rawOffer)) {
                continue;
            }

            // Verify exact product identity.
            if (!productMatcher.isMatch(product, rawOffer)) {
                continue;
            }

            Long matchedVariantId = findMatchingVariantId(
                    rawOffer.listingTitle(),
                    activeVariants
            );

            // Variant-specific refresh must never save
            // unknown, ambiguous, or different variants.
            if (requiredVariantId != null
                    && !Objects.equals(
                            requiredVariantId,
                            matchedVariantId
                    )) {
                continue;
            }

            String externalId = normalizeExternalId(
                    rawOffer.externalListingId()
            );

            if (externalId == null) {
                continue;
            }

            byte[] normalizedUrlHash;

            try {
                normalizedUrlHash = UrlHashUtil.generateHash(
                        rawOffer.listingUrl()
                );
            } catch (IllegalArgumentException exception) {
                continue;
            }

            Optional<ProductOffer> existingOffer =
                    productOfferRepository.findByStoreIdAndExternalListingId(
                            store.getId(),
                            externalId
                    );

            String currency = normalizeCurrency(rawOffer.currency());

            BigDecimal shippingCost = rawOffer.shippingCost() == null
                    ? BigDecimal.ZERO
                    : rawOffer.shippingCost();

            String availability = normalizeAvailability(
                    rawOffer.availability()
            );

            if (existingOffer.isPresent()) {

                ProductOffer offer = existingOffer.get();

                // Verify both product and store ownership.
                if (!Objects.equals(
                        offer.getProductId(),
                        product.getId()
                ) || !Objects.equals(
                        offer.getStoreId(),
                        store.getId()
                )) {
                    continue;
                }

                // Prevent an existing offer from being reassigned
                // to a different variant during variant-specific refresh.
                if (requiredVariantId != null
                        && offer.getVariantId() != null
                        && !Objects.equals(
                                offer.getVariantId(),
                                requiredVariantId
                        )) {
                    continue;
                }

                BigDecimal oldPrice = offer.getPrice();
                BigDecimal oldShipping = offer.getShippingCost();
                String oldCurrency = offer.getCurrency();

                offer.updateFromScraper(
                        externalId,
                        rawOffer.listingTitle().trim(),
                        rawOffer.sellerName(),
                        rawOffer.listingUrl().trim(),
                        rawOffer.price(),
                        shippingCost,
                        currency,
                        availability
                );

                offer.setNormalizedUrlHash(normalizedUrlHash);

                // Preserve an existing variant assignment when the
                // refreshed listing cannot identify a matching variant.
                if (matchedVariantId != null) {
                    offer.setVariantId(matchedVariantId);
                }

                productOfferRepository.saveAndFlush(offer);

                boolean priceChanged =
                        oldPrice.compareTo(rawOffer.price()) != 0
                        || oldShipping.compareTo(shippingCost) != 0
                        || !oldCurrency.equals(currency);

                if (priceChanged) {
                    savePriceHistory(offer);
                }

            } else {

                ProductOffer offer = new ProductOffer(
                        product.getId(),
                        store.getId(),
                        externalId,
                        rawOffer.listingTitle().trim(),
                        rawOffer.sellerName(),
                        rawOffer.listingUrl().trim(),
                        rawOffer.price(),
                        shippingCost,
                        currency,
                        availability
                );

                offer.setNormalizedUrlHash(normalizedUrlHash);
                offer.setVariantId(matchedVariantId);
                offer.markAsSeen();

                ProductOffer savedOffer =
                        productOfferRepository.saveAndFlush(offer);

                savePriceHistory(savedOffer);
            }

            savedCount++;
        }

        return savedCount;
    }

    private Product findActiveProduct(Long productId) {
        return productRepository
                .findByIdAndStatus(productId, "ACTIVE")
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Active product not found"
                        )
                );
    }

    private Store findActiveStore(String storeSlug) {
        return storeRepository
                .findBySlugAndIsActiveTrue(storeSlug)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Active store not found"
                        )
                );
    }

    private Long findMatchingVariantId(
            String listingTitle,
            List<ProductVariant> variants
    ) {
        if (listingTitle == null
                || listingTitle.isBlank()
                || variants == null
                || variants.isEmpty()) {
            return null;
        }

        String title = listingTitle
                .toLowerCase(Locale.ROOT)
                .replaceAll("[,]+", " ")
                .replaceAll("\\s+", " ")
                .trim();

        ProductVariant matchedVariant = null;

        for (ProductVariant variant : variants) {

            Integer storage = variant.getStorageGb();
            Integer ram = variant.getRamGb();
            String color = variant.getColor();

            if (storage == null
                    || !containsStorageValue(title, storage)) {
                continue;
            }

            if (ram != null
                    && !containsRamValue(title, ram)) {
                continue;
            }

            if (color != null
                    && !containsColor(title, color)) {
                continue;
            }

            // Multiple matching variants are ambiguous.
            if (matchedVariant != null) {
                return null;
            }

            matchedVariant = variant;
        }

        return matchedVariant == null
                ? null
                : matchedVariant.getId();
    }

    private boolean containsStorageValue(String title, int value) {

        Pattern pattern = Pattern.compile(
                "\\b" + value + "\\s*(?:gb|g)\\b(?!\\s*ram)",
                Pattern.CASE_INSENSITIVE
        );

        return pattern.matcher(title).find();
    }

    private boolean containsRamValue(String title, int value) {

        String number = String.valueOf(value);

        Pattern gbBeforeRam = Pattern.compile(
                "\\b" + number + "\\s*(?:gb|g)\\s*ram\\b",
                Pattern.CASE_INSENSITIVE
        );

        Pattern ramBeforeGb = Pattern.compile(
                "\\bram\\s*" + number + "\\s*(?:gb|g)\\b",
                Pattern.CASE_INSENSITIVE
        );

        return gbBeforeRam.matcher(title).find()
                || ramBeforeGb.matcher(title).find();
    }

    private boolean containsColor(String title, String color) {

        if (color == null || color.isBlank()) {
            return false;
        }

        String normalizedColor = color
                .toLowerCase(Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");

        String normalizedTitle = title
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .trim();

        Pattern pattern = Pattern.compile(
                "(?<![a-z0-9])"
                        + Pattern.quote(normalizedColor)
                        + "(?![a-z0-9])"
        );

        return pattern.matcher(normalizedTitle).find();
    }

    private boolean isValidOffer(RawOffer offer) {
        return offer != null
                && offer.listingTitle() != null
                && !offer.listingTitle().isBlank()
                && offer.listingUrl() != null
                && !offer.listingUrl().isBlank()
                && offer.price() != null
                && offer.price().compareTo(BigDecimal.ZERO) > 0;
    }

    private String normalizeExternalId(String externalId) {
        if (externalId == null || externalId.isBlank()) {
            return null;
        }

        return externalId.trim();
    }

    private String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank()) {
            return "PKR";
        }

        return currency.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeAvailability(String availability) {
        if (availability == null) {
            return "UNKNOWN";
        }

        String value = availability.trim().toUpperCase(Locale.ROOT);

        if (value.equals("IN_STOCK")
                || value.equals("OUT_OF_STOCK")
                || value.equals("UNKNOWN")) {
            return value;
        }

        return "UNKNOWN";
    }

    private void savePriceHistory(ProductOffer offer) {

        PriceHistory history = new PriceHistory(
                offer.getId(),
                offer.getPrice(),
                offer.getShippingCost(),
                offer.getCurrency()
        );

        priceHistoryRepository.save(history);
    }
}
