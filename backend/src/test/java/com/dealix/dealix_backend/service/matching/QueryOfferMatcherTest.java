package com.dealix.dealix_backend.service.matching;

import com.dealix.dealix_backend.service.scraping.RawOffer;
import com.dealix.dealix_backend.service.scraping.SearchQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QueryOfferMatcherTest {

    private QueryOfferMatcher matcher;

    @BeforeEach
    void setUp() {
        matcher = new QueryOfferMatcher(new TitleNormalizer());
    }

    private SearchQuery query(String value) {
        return new SearchQuery("", "", List.of(), "", value);
    }

    private RawOffer offer(String title) {
        return offer(title, Map.of());
    }

    private RawOffer offer(
            String title,
            Map<String, String> specifications
    ) {
        return new RawOffer(
                "test-123",
                title,
                "Test Seller",
                "https://example.com/product",
                new BigDecimal("200000"),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK",
                specifications
        );
    }

    @Test
    void shouldMatchExactPixel10Pro256GB() {
        assertTrue(matcher.isMatch(
                query("Google Pixel 10 Pro 256GB"),
                offer("Google Pixel 10 Pro 256GB Price in Pakistan")
        ));
    }

    @Test
    void shouldRejectPixel10ProXLWhenQueryIsPixel10Pro() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro 256GB"),
                offer("Google Pixel 10 Pro XL 256GB Price in Pakistan")
        ));
    }

    @Test
    void shouldRejectPixel10ProWhenQueryIsPixel10ProXL() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro XL 256GB"),
                offer("Google Pixel 10 Pro 256GB")
        ));
    }

    @Test
    void shouldRejectDifferentStorageCapacity() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro 256GB"),
                offer("Google Pixel 10 Pro 128GB")
        ));
    }

    @Test
    void shouldRejectMissingRequestedStorageCapacity() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro 256GB"),
                offer("Google Pixel 10 Pro Price in Pakistan")
        ));
    }

    @Test
    void shouldAcceptStorageWithDifferentSpacing() {
        assertTrue(matcher.isMatch(
                query("Google Pixel 10 Pro 256 GB"),
                offer("Google Pixel 10 Pro 256GB")
        ));
    }

    @Test
    void shouldRejectUltraVariant() {
        assertFalse(matcher.isMatch(
                query("Samsung Galaxy S26 256GB"),
                offer("Samsung Galaxy S26 Ultra 256GB")
        ));
    }

    @Test
    void shouldRejectPhoneCase() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro 256GB"),
                offer("Google Pixel 10 Pro 256GB Phone Case")
        ));
    }

    @Test
    void shouldRejectNullOffer() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro"),
                null
        ));
    }

    @Test
    void shouldRejectMissingListingTitle() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro"),
                offer(null)
        ));
    }

    @Test
    void shouldMatchStorageFromSpecifications() {
        assertTrue(matcher.isMatch(
                query("Google Pixel 10 Pro XL 256GB"),
                offer(
                        "Google Pixel 10 Pro XL Price in Pakistan",
                        Map.of("storage", "256 GB")
                )
        ));
    }

    @Test
    void shouldRejectConflictingStructuredStorage() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro XL 256GB"),
                offer(
                        "Google Pixel 10 Pro XL 256GB",
                        Map.of("storage", "512 GB")
                )
        ));
    }

    @Test
    void shouldMatchRamIndependentlyFromStorage() {
        assertTrue(matcher.isMatch(
                query("Google Pixel 10 Pro XL 16GB RAM"),
                offer(
                        "Google Pixel 10 Pro XL 256GB",
                        Map.of(
                                "ram", "16 GB",
                                "storage", "256 GB"
                        )
                )
        ));
    }

    @Test
    void shouldRejectDifferentRamCapacity() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro XL 16GB RAM"),
                offer(
                        "Google Pixel 10 Pro XL 256GB",
                        Map.of(
                                "ram", "8 GB",
                                "storage", "256 GB"
                        )
                )
        ));
    }

    @Test
    void shouldRejectMissingRequestedRamSpecification() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro XL 16GB RAM"),
                offer(
                        "Google Pixel 10 Pro XL 256GB",
                        Map.of("storage", "256 GB")
                )
        ));
    }

    @Test
    void shouldMatchRamAndStorageTogether() {
        assertTrue(matcher.isMatch(
                query("Google Pixel 10 Pro XL 16GB RAM 256GB storage"),
                offer(
                        "Google Pixel 10 Pro XL",
                        Map.of(
                                "ram", "16 GB",
                                "storage", "256 GB"
                        )
                )
        ));
    }

    @Test
    void shouldRejectWhenStorageIsWrongButRamIsCorrect() {
        assertFalse(matcher.isMatch(
                query("Google Pixel 10 Pro XL 16GB RAM 256GB storage"),
                offer(
                        "Google Pixel 10 Pro XL",
                        Map.of(
                                "ram", "16 GB",
                                "storage", "512 GB"
                        )
                )
        ));
    }
}