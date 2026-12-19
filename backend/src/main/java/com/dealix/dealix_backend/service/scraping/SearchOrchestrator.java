package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.entity.ProductVariant;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.ProductVariantRepository;
import com.dealix.dealix_backend.service.ScrapeLogService;
import com.dealix.dealix_backend.service.matching.PriceSanityChecker;
import com.dealix.dealix_backend.service.matching.ProductMatcher;
import com.dealix.dealix_backend.service.matching.QueryOfferMatcher;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

@Service
public class SearchOrchestrator {

    private static final int MIN_OFFERS_FOR_MEDIAN_FILTER = 3;

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final QueryBuilder queryBuilder;
    private final ScraperRegistry scraperRegistry;
    private final ScraperRateLimiter rateLimiter;
    private final ScraperCircuitBreaker circuitBreaker;
    private final ProductMatcher productMatcher;
    private final QueryOfferMatcher queryOfferMatcher;
    private final PriceSanityChecker priceSanityChecker;
    private final ScrapeLogService scrapeLogService;
    private final ScrapedOfferPersistenceService persistenceService;

    @Autowired
    public SearchOrchestrator(
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            QueryBuilder queryBuilder,
            ScraperRegistry scraperRegistry,
            ScraperRateLimiter rateLimiter,
            ScraperCircuitBreaker circuitBreaker,
            ProductMatcher productMatcher,
            QueryOfferMatcher queryOfferMatcher,
            PriceSanityChecker priceSanityChecker,
            ScrapeLogService scrapeLogService,
            ScrapedOfferPersistenceService persistenceService
    ) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.queryBuilder = queryBuilder;
        this.scraperRegistry = scraperRegistry;
        this.rateLimiter = rateLimiter;
        this.circuitBreaker = circuitBreaker;
        this.productMatcher = productMatcher;
        this.queryOfferMatcher = queryOfferMatcher;
        this.priceSanityChecker = priceSanityChecker;
        this.scrapeLogService = scrapeLogService;
        this.persistenceService = persistenceService;
    }

    // Backward-compatible constructor for existing tests/callers.
    public SearchOrchestrator(
            ProductRepository productRepository,
            QueryBuilder queryBuilder,
            ScraperRegistry scraperRegistry,
            ScraperRateLimiter rateLimiter,
            ScraperCircuitBreaker circuitBreaker,
            ProductMatcher productMatcher,
            PriceSanityChecker priceSanityChecker,
            ScrapeLogService scrapeLogService,
            ScrapedOfferPersistenceService persistenceService
    ) {
        this(
                productRepository,
                null,
                queryBuilder,
                scraperRegistry,
                rateLimiter,
                circuitBreaker,
                productMatcher,
                null,
                priceSanityChecker,
                scrapeLogService,
                persistenceService
        );
    }

    /**
     * Existing product search.
     */
    public List<RawOffer> searchProduct(Long productId) {

        Product product = productRepository.findById(productId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Product not found with ID: " + productId
                        )
                );

        return executeSearch(product, null).matchedOffers();
    }

    /**
     * General search for products that may not exist in the database.
     * Results are returned without persisting unknown products or offers.
     */
    public GeneralSearchResult searchByQuery(String userQuery) {

        if (userQuery == null || userQuery.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Search query is required"
            );
        }

        String normalizedQuery = userQuery.trim();

        if (normalizedQuery.length() > 200) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Search query must not exceed 200 characters"
            );
        }

        if (queryOfferMatcher == null) {
            throw new IllegalStateException(
                    "Query offer matcher is not configured"
            );
        }

        SearchQuery query = new SearchQuery(
                "",
                "",
                List.of(),
                "",
                normalizedQuery
        );

        List<RawOffer> matchedOffers = new ArrayList<>();
        List<StoreRefreshResult> storeResults = new ArrayList<>();

        for (StoreScraper scraper : scraperRegistry.getEnabledScrapers()) {

            String storeCode = scraper.storeCode();

            if (!circuitBreaker.isAvailable(storeCode)) {

                String message =
                        "Scraper temporarily disabled after repeated failures";

                saveLogSafely(
                        storeCode,
                        "CIRCUIT_OPEN",
                        0L,
                        0,
                        message
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "CIRCUIT_OPEN",
                        0L,
                        0,
                        0,
                        message
                ));

                continue;
            }

            long startTime = System.currentTimeMillis();

            try {

                rateLimiter.waitBeforeRequest(storeCode);

                List<RawOffer> rawOffers = scraper.search(query);

                if (rawOffers == null) {
                    rawOffers = List.of();
                }

                List<RawOffer> storeMatches = rawOffers.stream()
                        .filter(Objects::nonNull)
                        .filter(offer ->
                                queryOfferMatcher.isMatch(query, offer)
                        )
                        .toList();

                List<RawOffer> validOffers =
                        filterUnreasonablePrices(storeMatches);

                matchedOffers.addAll(validOffers);

                circuitBreaker.recordSuccess(storeCode);

                long duration = System.currentTimeMillis() - startTime;

                // Unknown product offers are intentionally not persisted.
                saveLogSafely(
                        storeCode,
                        "SUCCESS",
                        duration,
                        validOffers.size(),
                        null
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "SUCCESS",
                        duration,
                        validOffers.size(),
                        0,
                        null
                ));

            } catch (Exception exception) {

                circuitBreaker.recordFailure(storeCode);

                long duration = System.currentTimeMillis() - startTime;
                String error = errorMessage(exception);

                saveLogSafely(
                        storeCode,
                        "FAILED",
                        duration,
                        0,
                        error
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "FAILED",
                        duration,
                        0,
                        0,
                        error
                ));
            }
        }

        return new GeneralSearchResult(
                normalizedQuery,
                List.copyOf(matchedOffers),
                List.copyOf(storeResults)
        );
    }

    /**
     * Existing general product refresh.
     */
    public RefreshResult refreshProduct(Long productId) {

        Product product = findActiveProduct(productId);

        SearchExecution execution = executeSearch(product, null);

        return toRefreshResult(product, execution);
    }

    /**
     * Existing variant-specific refresh.
     */
    public RefreshResult refreshProduct(
            Long productId,
            Long variantId
    ) {

        if (variantId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Variant ID is required"
            );
        }

        Product product = findActiveProduct(productId);

        if (variantRepository == null) {
            throw new IllegalStateException(
                    "Product variant repository is not configured"
            );
        }

        ProductVariant variant = variantRepository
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

        SearchExecution execution = executeSearch(product, variant);

        return toRefreshResult(product, execution);
    }

    private Product findActiveProduct(Long productId) {

        return productRepository
                .findByIdAndStatus(productId, "ACTIVE")
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Active product not found with ID: " + productId
                        )
                );
    }

    private RefreshResult toRefreshResult(
            Product product,
            SearchExecution execution
    ) {
        return new RefreshResult(
                product.getId(),
                product.getName(),
                execution.matchedOffers(),
                execution.storeResults()
        );
    }

    private SearchExecution executeSearch(
            Product product,
            ProductVariant variant
    ) {

        SearchQuery query = variant == null
                ? queryBuilder.build(product)
                : queryBuilder.build(product, variant);

        List<RawOffer> matchedOffers = new ArrayList<>();
        List<StoreRefreshResult> storeResults = new ArrayList<>();

        for (StoreScraper scraper : scraperRegistry.getEnabledScrapers()) {

            String storeCode = scraper.storeCode();

            if (!circuitBreaker.isAvailable(storeCode)) {

                String message =
                        "Scraper temporarily disabled after repeated failures";

                saveLogSafely(
                        storeCode,
                        "CIRCUIT_OPEN",
                        0L,
                        0,
                        message
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "CIRCUIT_OPEN",
                        0L,
                        0,
                        0,
                        message
                ));

                continue;
            }

            long startTime = System.currentTimeMillis();

            List<RawOffer> storeMatches;

            try {

                rateLimiter.waitBeforeRequest(storeCode);

                List<RawOffer> rawOffers = scraper.search(query);

                if (rawOffers == null) {
                    rawOffers = List.of();
                }

                storeMatches = rawOffers.stream()
                        .filter(Objects::nonNull)
                        .filter(offer ->
                                productMatcher.isMatch(product, offer)
                        )
                        .filter(offer ->
                                variant == null
                                        || matchesVariant(
                                                offer.listingTitle(),
                                                variant
                                        )
                        )
                        .toList();

                circuitBreaker.recordSuccess(storeCode);

            } catch (Exception exception) {

                circuitBreaker.recordFailure(storeCode);

                long duration = System.currentTimeMillis() - startTime;
                String error = errorMessage(exception);

                saveLogSafely(
                        storeCode,
                        "FAILED",
                        duration,
                        0,
                        error
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "FAILED",
                        duration,
                        0,
                        0,
                        error
                ));

                continue;
            }

            List<RawOffer> validOffers =
                    filterUnreasonablePrices(storeMatches);

            matchedOffers.addAll(validOffers);

            long duration = System.currentTimeMillis() - startTime;

            try {

                int savedCount = variant == null
                        ? persistenceService.saveOffers(
                                product.getId(),
                                storeCode,
                                validOffers
                        )
                        : persistenceService.saveOffersForVariant(
                                product.getId(),
                                storeCode,
                                variant.getId(),
                                validOffers
                        );

                saveLogSafely(
                        storeCode,
                        "SUCCESS",
                        duration,
                        savedCount,
                        null
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "SUCCESS",
                        duration,
                        validOffers.size(),
                        savedCount,
                        null
                ));

            } catch (Exception exception) {

                String error = errorMessage(exception);

                saveLogSafely(
                        storeCode,
                        "PERSISTENCE_FAILED",
                        duration,
                        0,
                        error
                );

                storeResults.add(new StoreRefreshResult(
                        storeCode,
                        "PERSISTENCE_FAILED",
                        duration,
                        validOffers.size(),
                        0,
                        error
                ));
            }
        }

        return new SearchExecution(
                List.copyOf(matchedOffers),
                List.copyOf(storeResults)
        );
    }

    /**
     * Checks the listing against every known specification
     * of the selected variant.
     */
    private boolean matchesVariant(
            String listingTitle,
            ProductVariant variant
    ) {

        if (listingTitle == null || listingTitle.isBlank()) {
            return false;
        }

        String title = listingTitle
                .toLowerCase(java.util.Locale.ROOT)
                .replaceAll("[,]+", " ")
                .replaceAll("\\s+", " ")
                .trim();

        Integer storage = variant.getStorageGb();
        Integer ram = variant.getRamGb();
        String color = variant.getColor();

        if (storage == null
                || !containsStorageValue(title, storage)) {
            return false;
        }

        if (ram != null && !containsRamValue(title, ram)) {
            return false;
        }

        if (color != null && !containsColor(title, color)) {
            return false;
        }

        return true;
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
                .toLowerCase(java.util.Locale.ROOT)
                .trim()
                .replaceAll("\\s+", " ");

        Pattern pattern = Pattern.compile(
                "(?<![a-z0-9])"
                        + Pattern.quote(normalizedColor)
                        + "(?![a-z0-9])"
        );

        return pattern.matcher(title).find();
    }

    private List<RawOffer> filterUnreasonablePrices(
            List<RawOffer> offers
    ) {

        List<RawOffer> validOffers = offers.stream()
                .filter(Objects::nonNull)
                .filter(offer ->
                        offer.price() != null
                        && offer.price().compareTo(BigDecimal.ZERO) > 0
                )
                .toList();

        if (validOffers.size() < MIN_OFFERS_FOR_MEDIAN_FILTER) {
            return validOffers;
        }

        List<BigDecimal> prices = validOffers.stream()
                .map(RawOffer::price)
                .toList();

        return validOffers.stream()
                .filter(offer ->
                        priceSanityChecker.isPriceSane(
                                offer.price(),
                                prices
                        )
                )
                .toList();
    }

    private String errorMessage(Exception exception) {

        if (exception.getMessage() == null
                || exception.getMessage().isBlank()) {
            return exception.getClass().getSimpleName();
        }

        return exception.getMessage();
    }

    private void saveLogSafely(
            String storeCode,
            String status,
            long durationMs,
            int offersCount,
            String errorMessage
    ) {
        try {
            scrapeLogService.saveLog(
                    storeCode,
                    status,
                    durationMs,
                    offersCount,
                    errorMessage
            );
        } catch (Exception ignored) {
            // Logging failure should not stop the search process.
        }
    }

    private record SearchExecution(
            List<RawOffer> matchedOffers,
            List<StoreRefreshResult> storeResults
    ) {
    }

    public record GeneralSearchResult(
            String query,
            List<RawOffer> matchedOffers,
            List<StoreRefreshResult> storeResults
    ) {
    }

    public record RefreshResult(
            Long productId,
            String productName,
            List<RawOffer> matchedOffers,
            List<StoreRefreshResult> storeResults
    ) {
    }

    public record StoreRefreshResult(
            String storeCode,
            String status,
            Long durationMs,
            Integer matchedOffersCount,
            Integer savedOffersCount,
            String errorMessage
    ) {
    }
}