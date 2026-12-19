
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScraperRateLimiterTest {

    @Test
    void shouldAcceptValidStoreCode() {
        ScraperRateLimiter limiter = new ScraperRateLimiter();

        assertDoesNotThrow(() -> limiter.waitBeforeRequest("telemart"));
    }

    @Test
    void shouldRejectNullStoreCode() {
        ScraperRateLimiter limiter = new ScraperRateLimiter();

        assertThrows(
                IllegalArgumentException.class,
                () -> limiter.waitBeforeRequest(null)
        );
    }

    @Test
    void shouldRejectBlankStoreCode() {
        ScraperRateLimiter limiter = new ScraperRateLimiter();

        assertThrows(
                IllegalArgumentException.class,
                () -> limiter.waitBeforeRequest(" ")
        );
    }

    @Test
    void shouldTrackDifferentStoresIndependently() {
        ScraperRateLimiter limiter = new ScraperRateLimiter();

        assertDoesNotThrow(() -> {
            limiter.waitBeforeRequest("telemart");
            limiter.waitBeforeRequest("priceoye");
        });
    }
}
