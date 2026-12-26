
package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.PriceHistoryRepository;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.util.UrlHashUtil;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@SpringBootTest
@Transactional
class DarazPersistenceIntegrationTest {

    @Autowired
    private DarazScraper darazScraper;

    @Autowired
    private MegaPkScraper megaPkScraper;

    @Autowired
    private ScraperRegistry scraperRegistry;

    @Autowired
    private SearchOrchestrator searchOrchestrator;

    @Autowired
    private ScrapedOfferPersistenceService persistenceService;

    @Autowired
    private ProductOfferRepository productOfferRepository;

    @Autowired
    private PriceHistoryRepository priceHistoryRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Test
    @Rollback
    void shouldFetchAndPersistLiveDarazOffersForProductVariant() {

        assumeTrue(
                System.getenv("APIFY_API_TOKEN") != null
                        && !System.getenv("APIFY_API_TOKEN").isBlank(),
                "APIFY_API_TOKEN is not configured"
        );

        assumeTrue(
                System.getenv("SCRAPE_DO_TOKEN") != null
                        && !System.getenv("SCRAPE_DO_TOKEN").isBlank(),
                "SCRAPE_DO_TOKEN is not configured"
        );

        ReflectionTestUtils.setField(
                darazScraper,
                "enabled",
                true
        );

        ReflectionTestUtils.setField(
                megaPkScraper,
                "enabled",
                false
        );

        List<StoreScraper> enabledScrapers =
                scraperRegistry.getEnabledScrapers();

        assertEquals(1, enabledScrapers.size());

        assertEquals(
                "DARAZ",
                enabledScrapers.get(0).storeCode()
        );

        Long productId = 4L;
        Long variantId = 1L;

        var darazStore = storeRepository
                .findBySlugAndIsActiveTrue("daraz")
                .orElseThrow(() ->
                        new AssertionError(
                                "Active Daraz store must exist in MySQL"
                        )
                );

        SearchOrchestrator.RefreshResult result =
                searchOrchestrator.refreshProduct(
                        productId,
                        variantId
                );

        assertNotNull(result);

        SearchOrchestrator.StoreRefreshResult darazResult =
                result.storeResults()
                        .stream()
                        .filter(store ->
                                "DARAZ".equalsIgnoreCase(
                                        store.storeCode()
                                )
                        )
                        .findFirst()
                        .orElseThrow(() ->
                                new AssertionError(
                                        "Daraz result was not returned"
                                )
                        );

        assertEquals(
                "SUCCESS",
                darazResult.status(),
                "Daraz scraping or persistence failed: "
                        + darazResult.errorMessage()
        );

        assertTrue(darazResult.matchedOffersCount() > 0);
        assertTrue(darazResult.savedOffersCount() > 0);

        List<ProductOffer> savedOffers =
                productOfferRepository
                        .findAllByProductIdAndVariantIdAndStatusOrderByPriceAsc(
                                productId,
                                variantId,
                                "ACTIVE"
                        )
                        .stream()
                        .filter(offer ->
                                offer.getStoreId().equals(
                                        darazStore.getId()
                                )
                        )
                        .toList();

        assertFalse(savedOffers.isEmpty());

        Map<String, ProductOffer> savedByExternalId =
                savedOffers.stream()
                        .filter(offer ->
                                offer.getExternalListingId() != null
                        )
                        .collect(Collectors.toMap(
                                ProductOffer::getExternalListingId,
                                Function.identity(),
                                (first, second) -> second
                        ));

        List<RawOffer> matchedOffers = result.matchedOffers();

        assertFalse(matchedOffers.isEmpty());

        int verifiedCount = 0;

        for (RawOffer rawOffer : matchedOffers) {

            assertNotNull(rawOffer.externalListingId());
            assertNotNull(rawOffer.listingUrl());
            assertNotNull(rawOffer.price());

            ProductOffer savedOffer =
                    savedByExternalId.get(
                            rawOffer.externalListingId()
                    );

            if (savedOffer == null) {
                continue;
            }

            assertEquals(productId, savedOffer.getProductId());
            assertEquals(variantId, savedOffer.getVariantId());

            assertEquals(
                    rawOffer.listingUrl(),
                    savedOffer.getListingUrl()
            );

            assertEquals(
                    rawOffer.price(),
                    savedOffer.getPrice()
            );

            byte[] actualHash =
                    savedOffer.getNormalizedUrlHash();

            assertNotNull(actualHash);
            assertEquals(32, actualHash.length);

            assertArrayEquals(
                    UrlHashUtil.generateHash(rawOffer.listingUrl()),
                    actualHash
            );

            verifiedCount++;
        }

        assertTrue(
                verifiedCount > 0,
                "No matched live Daraz listing could be verified in MySQL"
        );

        assertTrue(
                darazResult.savedOffersCount() >= verifiedCount
        );

        System.out.println("===== DARAZ PERSISTENCE INTEGRATION =====");
        System.out.println("Product ID: " + productId);
        System.out.println("Variant ID: " + variantId);
        System.out.println("Matched offers: " + darazResult.matchedOffersCount());
        System.out.println("Saved offers: " + darazResult.savedOffersCount());
        System.out.println("Verified DB records: " + verifiedCount);
        System.out.println("URL hashes: VERIFIED");
        System.out.println("Variant assignments: VERIFIED");
        System.out.println("=========================================");
    }

    @Test
    @Rollback
    void shouldUpsertExistingOfferWithoutCreatingDuplicatesOrUnchangedHistory() {

        Long productId = 4L;
        Long variantId = 1L;

        var darazStore = storeRepository
                .findBySlugAndIsActiveTrue("daraz")
                .orElseThrow(() ->
                        new AssertionError(
                                "Active Daraz store must exist"
                        )
                );

        String externalId =
                "DARAZ-UPSERT-TEST-" + UUID.randomUUID();

        long initialOfferCount =
                productOfferRepository.count();

        // First refresh: insert a new offer.
        RawOffer firstOffer = createTestOffer(
                externalId,
                new BigDecimal("245000")
        );

        int firstSavedCount =
                persistenceService.saveOffersForVariant(
                        productId,
                        "daraz",
                        variantId,
                        List.of(firstOffer)
                );

        assertEquals(1, firstSavedCount);

        ProductOffer insertedOffer =
                productOfferRepository
                        .findByStoreIdAndExternalListingId(
                                darazStore.getId(),
                                externalId
                        )
                        .orElseThrow(() ->
                                new AssertionError(
                                        "First offer was not inserted"
                                )
                        );

        Long originalOfferId = insertedOffer.getId();

        assertEquals(productId, insertedOffer.getProductId());
        assertEquals(variantId, insertedOffer.getVariantId());

        assertEquals(
                initialOfferCount + 1,
                productOfferRepository.count(),
                "Exactly one new offer should be inserted"
        );

        List<?> initialHistory =
                priceHistoryRepository
                        .findAllByOfferIdOrderByRecordedAtAscIdAsc(
                                originalOfferId
                        );

        assertEquals(
                1,
                initialHistory.size(),
                "New offer should create its initial price history"
        );

        // Second refresh: same listing and same price.
        int secondSavedCount =
                persistenceService.saveOffersForVariant(
                        productId,
                        "daraz",
                        variantId,
                        List.of(firstOffer)
                );

        assertEquals(1, secondSavedCount);

        ProductOffer secondRefreshOffer =
                productOfferRepository
                        .findByStoreIdAndExternalListingId(
                                darazStore.getId(),
                                externalId
                        )
                        .orElseThrow();

        assertEquals(
                originalOfferId,
                secondRefreshOffer.getId(),
                "Existing offer ID must remain unchanged"
        );

        assertEquals(
                initialOfferCount + 1,
                productOfferRepository.count(),
                "Second refresh must not create a duplicate"
        );

        assertEquals(
                1,
                priceHistoryRepository
                        .findAllByOfferIdOrderByRecordedAtAscIdAsc(
                                originalOfferId
                        )
                        .size(),
                "Unchanged price must not create another history entry"
        );

        // Third refresh: price changes.
        RawOffer changedPriceOffer = createTestOffer(
                externalId,
                new BigDecimal("246000")
        );

        int thirdSavedCount =
                persistenceService.saveOffersForVariant(
                        productId,
                        "daraz",
                        variantId,
                        List.of(changedPriceOffer)
                );

        assertEquals(1, thirdSavedCount);

        ProductOffer updatedOffer =
                productOfferRepository
                        .findByStoreIdAndExternalListingId(
                                darazStore.getId(),
                                externalId
                        )
                        .orElseThrow();

        assertEquals(originalOfferId, updatedOffer.getId());

        assertEquals(
                0,
                new BigDecimal("246000").compareTo(
                        updatedOffer.getPrice()
                ),
                "Existing offer price should be updated"
        );

        assertEquals(
                initialOfferCount + 1,
                productOfferRepository.count(),
                "Price update must not create another offer"
        );

        assertEquals(
                2,
                priceHistoryRepository
                        .findAllByOfferIdOrderByRecordedAtAscIdAsc(
                                originalOfferId
                        )
                        .size(),
                "Changed price should create exactly one new history entry"
        );

        // Fourth refresh: repeat the updated price.
        int fourthSavedCount =
                persistenceService.saveOffersForVariant(
                        productId,
                        "daraz",
                        variantId,
                        List.of(changedPriceOffer)
                );

        assertEquals(1, fourthSavedCount);

        assertEquals(
                2,
                priceHistoryRepository
                        .findAllByOfferIdOrderByRecordedAtAscIdAsc(
                                originalOfferId
                        )
                        .size(),
                "Repeated unchanged price must not create extra history"
        );

        assertEquals(
                initialOfferCount + 1,
                productOfferRepository.count()
        );

        System.out.println("===== DARAZ UPSERT INTEGRATION =====");
        System.out.println("External ID: " + externalId);
        System.out.println("Original offer ID: " + originalOfferId);
        System.out.println("Duplicate offers: NONE");
        System.out.println("Same-price history entries: 1");
        System.out.println("Changed-price history entries: 2");
        System.out.println("Offer ID preserved: VERIFIED");
        System.out.println("Price update: VERIFIED");
        System.out.println("====================================");
    }

    private RawOffer createTestOffer(
            String externalId,
            BigDecimal price
    ) {
        return new RawOffer(
                externalId,
                "Samsung Galaxy S26 256GB",
                "Dealix Integration Test Seller",
                "https://www.daraz.pk/products/"
                        + externalId.toLowerCase()
                        + ".html",
                price,
                new BigDecimal("250"),
                "PKR",
                "IN_STOCK",
                Map.of()
        );
    }
}
