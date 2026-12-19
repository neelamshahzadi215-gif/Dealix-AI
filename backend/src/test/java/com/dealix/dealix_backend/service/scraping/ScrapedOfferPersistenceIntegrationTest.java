
package com.dealix.dealix_backend.service.scraping;

import com.dealix.dealix_backend.entity.ProductOffer;
import com.dealix.dealix_backend.repository.ProductOfferRepository;
import com.dealix.dealix_backend.repository.ProductRepository;
import com.dealix.dealix_backend.repository.StoreRepository;
import com.dealix.dealix_backend.util.UrlHashUtil;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "gemini.api-key=test-key",
        "gemini.enabled=false"
})
@Transactional
class ScrapedOfferPersistenceIntegrationTest {

    @Autowired
    private ScrapedOfferPersistenceService persistenceService;

    @Autowired
    private ProductOfferRepository productOfferRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private StoreRepository storeRepository;

    @Test
    @Rollback
    void shouldPersistNormalizedUrlHashInMySql() {

        Long productId = 4L;
        String storeSlug = "priceoye";

        assertTrue(
                productRepository.findByIdAndStatus(productId, "ACTIVE").isPresent(),
                "Active test product must exist"
        );

        assertTrue(
                storeRepository.findBySlugAndIsActiveTrue(storeSlug).isPresent(),
                "Active PriceOye store must exist"
        );

        String externalId = "IT-URL-HASH-" + UUID.randomUUID();

        String listingUrl =
                "https://priceoye.pk/integration-test/product?variant=256gb";

        RawOffer rawOffer = new RawOffer(
                externalId,
                "Integration Test Samsung Galaxy S26",
                "Integration Test Seller",
                listingUrl,
                new BigDecimal("123456.00"),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK"
        );

        int savedCount = persistenceService.saveOffers(
                productId,
                storeSlug,
                List.of(rawOffer)
        );

        assertEquals(1, savedCount);

        Long storeId = storeRepository
                .findBySlugAndIsActiveTrue(storeSlug)
                .orElseThrow()
                .getId();

        ProductOffer savedOffer = productOfferRepository
                .findByStoreIdAndExternalListingId(storeId, externalId)
                .orElseThrow(() ->
                        new AssertionError("Offer was not persisted in MySQL")
                );

        byte[] expectedHash = UrlHashUtil.generateHash(listingUrl);
        byte[] actualHash = savedOffer.getNormalizedUrlHash();

        assertNotNull(actualHash, "URL hash must not be null");
        assertEquals(32, actualHash.length, "SHA-256 hash must be 32 bytes");
        assertArrayEquals(expectedHash, actualHash);

        assertEquals(externalId, savedOffer.getExternalListingId());
        assertEquals(productId, savedOffer.getProductId());
    }
}
