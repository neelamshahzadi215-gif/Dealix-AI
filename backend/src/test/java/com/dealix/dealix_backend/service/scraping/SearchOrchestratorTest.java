
package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.service.ScrapeLogService;
import com.dealix.dealix_backend.service.matching.PriceSanityChecker;
import com.dealix.dealix_backend.service.matching.ProductMatcher;
import com.dealix.dealix_backend.service.matching.QueryOfferMatcher;
import com.dealix.dealix_backend.service.matching.TitleNormalizer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SearchOrchestratorTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private QueryBuilder queryBuilder;

    @Mock
    private ScraperRegistry scraperRegistry;

    @Mock
    private ScraperRateLimiter rateLimiter;

    @Mock
    private ScraperCircuitBreaker circuitBreaker;

    @Mock
    private ProductMatcher productMatcher;

    @Mock
    private ScrapeLogService scrapeLogService;

    @Mock
    private ScrapedOfferPersistenceService persistenceService;

    @Mock
    private Product product;

    @Mock
    private StoreScraper scraper;

    private SearchOrchestrator orchestrator;

    private final SearchQuery searchQuery = new SearchQuery(
            "Samsung",
            "S25",
            List.of(),
            "",
            "Samsung S25"
    );

    @BeforeEach
    void setUp() {

        orchestrator = new SearchOrchestrator(
                productRepository,
                queryBuilder,
                scraperRegistry,
                rateLimiter,
                circuitBreaker,
                productMatcher,
                new PriceSanityChecker(),
                scrapeLogService,
                persistenceService
        );

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(product));

        when(product.getId()).thenReturn(1L);

        when(queryBuilder.build(product))
                .thenReturn(searchQuery);

        when(scraper.storeCode())
                .thenReturn("priceoye");

        when(scraperRegistry.getEnabledScrapers())
                .thenReturn(List.of(scraper));

        when(circuitBreaker.isAvailable("priceoye"))
                .thenReturn(true);
    }

    @Test
    void shouldThrowExceptionWhenProductDoesNotExist() {

        when(productRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> orchestrator.searchProduct(99L)
        );

        verifyNoInteractions(scraperRegistry);
    }

    @Test
    void shouldReturnAndPersistMatchingOffers() {

        RawOffer offer = createOffer(
                "Samsung Galaxy S25",
                "120000"
        );

        when(scraper.search(searchQuery))
                .thenReturn(List.of(offer));

        when(productMatcher.isMatch(product, offer))
                .thenReturn(true);

        when(persistenceService.saveOffers(
                1L,
                "priceoye",
                List.of(offer)
        )).thenReturn(1);

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertEquals(1, result.size());
        assertEquals(offer, result.get(0));

        verify(persistenceService).saveOffers(
                1L,
                "priceoye",
                List.of(offer)
        );

        verify(circuitBreaker).recordSuccess("priceoye");
    }

    @Test
    void shouldRejectInvalidPricesBeforePersistence() {

        RawOffer validOffer = createOffer(
                "Samsung Galaxy S25",
                "120000"
        );

        RawOffer zeroPriceOffer = createOffer(
                "Samsung Galaxy S25",
                "0"
        );

        RawOffer negativePriceOffer = createOffer(
                "Samsung Galaxy S25",
                "-100"
        );

        when(scraper.search(searchQuery))
                .thenReturn(List.of(
                        validOffer,
                        zeroPriceOffer,
                        negativePriceOffer
                ));

        when(productMatcher.isMatch(eq(product), any(RawOffer.class)))
                .thenReturn(true);

        when(persistenceService.saveOffers(
                1L,
                "priceoye",
                List.of(validOffer)
        )).thenReturn(1);

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertEquals(1, result.size());
        assertEquals(validOffer, result.get(0));

        verify(persistenceService).saveOffers(
                1L,
                "priceoye",
                List.of(validOffer)
        );
    }

    @Test
    void shouldFilterUnreasonablePricesBeforePersistence() {

        RawOffer offer1 = createOffer(
                "Samsung Galaxy S25",
                "100000"
        );

        RawOffer offer2 = createOffer(
                "Samsung Galaxy S25",
                "110000"
        );

        RawOffer offer3 = createOffer(
                "Samsung Galaxy S25",
                "10000000"
        );

        when(scraper.search(searchQuery))
                .thenReturn(List.of(offer1, offer2, offer3));

        when(productMatcher.isMatch(eq(product), any(RawOffer.class)))
                .thenReturn(true);

        when(persistenceService.saveOffers(
                1L,
                "priceoye",
                List.of(offer1, offer2)
        )).thenReturn(2);

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertEquals(2, result.size());
        assertTrue(result.contains(offer1));
        assertTrue(result.contains(offer2));
        assertFalse(result.contains(offer3));

        verify(persistenceService).saveOffers(
                1L,
                "priceoye",
                List.of(offer1, offer2)
        );
    }

    @Test
    void shouldRecordCircuitBreakerFailureWhenScraperFails() {

        when(scraper.search(searchQuery))
                .thenThrow(new RuntimeException("Website unavailable"));

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertTrue(result.isEmpty());

        verify(circuitBreaker).recordFailure("priceoye");

        verify(circuitBreaker, never())
                .recordSuccess("priceoye");

        verify(persistenceService, never())
                .saveOffers(
                        anyLong(),
                        anyString(),
                        anyList()
                );
    }

    @Test
    void shouldNotRecordCircuitBreakerFailureWhenPersistenceFails() {

        RawOffer offer = createOffer(
                "Samsung Galaxy S25",
                "120000"
        );

        when(scraper.search(searchQuery))
                .thenReturn(List.of(offer));

        when(productMatcher.isMatch(product, offer))
                .thenReturn(true);

        when(persistenceService.saveOffers(
                1L,
                "priceoye",
                List.of(offer)
        )).thenThrow(new RuntimeException("Database error"));

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertEquals(1, result.size());

        verify(circuitBreaker).recordSuccess("priceoye");

        verify(circuitBreaker, never())
                .recordFailure("priceoye");

        verify(scrapeLogService).saveLog(
                eq("priceoye"),
                eq("PERSISTENCE_FAILED"),
                anyLong(),
                eq(0),
                eq("Database error")
        );
    }

    @Test
    void shouldContinueWhenLoggingFails() {

        RawOffer offer = createOffer(
                "Samsung Galaxy S25",
                "120000"
        );

        when(scraper.search(searchQuery))
                .thenReturn(List.of(offer));

        when(productMatcher.isMatch(product, offer))
                .thenReturn(true);

        when(persistenceService.saveOffers(
                1L,
                "priceoye",
                List.of(offer)
        )).thenReturn(1);

        when(scrapeLogService.saveLog(
                anyString(),
                anyString(),
                anyLong(),
                anyInt(),
                nullable(String.class)
        )).thenThrow(new RuntimeException("Logging unavailable"));

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertEquals(1, result.size());
    }

    @Test
    void shouldSkipStoreWhenCircuitBreakerIsOpen() {

        when(circuitBreaker.isAvailable("priceoye"))
                .thenReturn(false);

        List<RawOffer> result =
                orchestrator.searchProduct(1L);

        assertTrue(result.isEmpty());

        verify(scraper, never()).search(any());

        verify(persistenceService, never())
                .saveOffers(
                        anyLong(),
                        anyString(),
                        anyList()
                );

        verify(scrapeLogService).saveLog(
                eq("priceoye"),
                eq("CIRCUIT_OPEN"),
                eq(0L),
                eq(0),
                anyString()
        );
    }

    @Test
    void shouldPersistOnlyCorrectPriceOyeModelMatches() {

        Product realProduct = new Product(
                1L,
                "Samsung Galaxy S25 Ultra",
                "Samsung",
                "Galaxy S25 Ultra",
                null,
                null,
                null,
                "ACTIVE"
        );

        // Product ID is generated by JPA, so set it explicitly for this unit test.
        org.springframework.test.util.ReflectionTestUtils.setField(
                realProduct,
                "id",
                1L
        );

        ProductMatcher realMatcher =
                new ProductMatcher(new TitleNormalizer());

        SearchOrchestrator realMatcherOrchestrator =
                new SearchOrchestrator(
                        productRepository,
                        queryBuilder,
                        scraperRegistry,
                        rateLimiter,
                        circuitBreaker,
                        realMatcher,
                        new PriceSanityChecker(),
                        scrapeLogService,
                        persistenceService
                );

        RawOffer s25_512 = createOffer(
                "Samsung Galaxy S25 Ultra 512GB",
                "354999"
        );

        RawOffer s25_256 = createOffer(
                "Samsung Galaxy S25 Ultra 256GB",
                "332999"
        );

        RawOffer s26 = createOffer(
                "Samsung Galaxy S26 Ultra 512GB",
                "439495"
        );

        RawOffer fold8 = createOffer(
                "Samsung Galaxy Z Fold8 Ultra",
                "769999"
        );

        when(productRepository.findById(1L))
                .thenReturn(Optional.of(realProduct));

        when(queryBuilder.build(realProduct))
                .thenReturn(searchQuery);

        when(scraper.search(searchQuery))
                .thenReturn(List.of(
                        s25_512,
                        s25_256,
                        s26,
                        fold8
                ));

        when(persistenceService.saveOffers(
                1L,
                "priceoye",
                List.of(s25_512, s25_256)
        )).thenReturn(2);

        List<RawOffer> result =
                realMatcherOrchestrator.searchProduct(1L);

        assertEquals(2, result.size());

        assertTrue(result.contains(s25_512));
        assertTrue(result.contains(s25_256));

        assertFalse(result.contains(s26));
        assertFalse(result.contains(fold8));

        verify(persistenceService).saveOffers(
                1L,
                "priceoye",
                List.of(s25_512, s25_256)
        );

        verify(circuitBreaker).recordSuccess("priceoye");
    }

    @Test
    void shouldReturnOnlyMatchingDarazOffersForGeneralSearch() {

        QueryOfferMatcher realQueryMatcher =
                new QueryOfferMatcher(new TitleNormalizer());

        SearchOrchestrator darazOrchestrator =
                new SearchOrchestrator(
                        productRepository,
                        null,
                        queryBuilder,
                        scraperRegistry,
                        rateLimiter,
                        circuitBreaker,
                        productMatcher,
                        realQueryMatcher,
                        new PriceSanityChecker(),
                        scrapeLogService,
                        persistenceService
                );

        RawOffer validOffer = createOffer(
                "Samsung Galaxy S26 - 256 GB",
                "283999"
        );

        RawOffer accessoryOffer = createOffer(
                "Samsung Galaxy S26 back cover",
                "499"
        );

        when(scraper.storeCode()).thenReturn("DARAZ");

        when(circuitBreaker.isAvailable("DARAZ"))
                .thenReturn(true);

        when(scraper.search(any(SearchQuery.class)))
                .thenReturn(List.of(validOffer, accessoryOffer));

        SearchOrchestrator.GeneralSearchResult result =
                darazOrchestrator.searchByQuery("Samsung Galaxy S26");

        assertEquals(1, result.matchedOffers().size());

        assertEquals(validOffer, result.matchedOffers().get(0));

        assertEquals(1, result.storeResults().size());

        SearchOrchestrator.StoreRefreshResult storeResult =
                result.storeResults().get(0);

        assertEquals("DARAZ", storeResult.storeCode());
        assertEquals("SUCCESS", storeResult.status());
        assertEquals(1, storeResult.matchedOffersCount());

        verify(rateLimiter).waitBeforeRequest("DARAZ");

        verify(circuitBreaker).recordSuccess("DARAZ");

        verifyNoInteractions(persistenceService);
    }

    private RawOffer createOffer(
            String title,
            String price
    ) {

        return new RawOffer(
                "test-id",
                title,
                "Test Store",
                "https://example.com/product",
                new BigDecimal(price),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK"
        );
    }
}