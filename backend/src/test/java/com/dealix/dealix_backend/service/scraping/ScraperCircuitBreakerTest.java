
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScraperCircuitBreakerTest {

    @Test
    void shouldAllowStoreInitially() {
        ScraperCircuitBreaker breaker = new ScraperCircuitBreaker();

        assertTrue(breaker.isAvailable("telemart"));
    }

    @Test
    void shouldOpenAfterThreeFailures() {
        ScraperCircuitBreaker breaker = new ScraperCircuitBreaker();

        breaker.recordFailure("telemart");
        breaker.recordFailure("telemart");

        assertTrue(breaker.isAvailable("telemart"));

        breaker.recordFailure("telemart");

        assertFalse(breaker.isAvailable("telemart"));
    }

    @Test
    void shouldResetFailuresAfterSuccess() {
        ScraperCircuitBreaker breaker = new ScraperCircuitBreaker();

        breaker.recordFailure("telemart");
        breaker.recordFailure("telemart");
        breaker.recordSuccess("telemart");

        assertTrue(breaker.isAvailable("telemart"));
    }

    @Test
    void shouldTrackStoresIndependently() {
        ScraperCircuitBreaker breaker = new ScraperCircuitBreaker();

        breaker.recordFailure("telemart");
        breaker.recordFailure("telemart");
        breaker.recordFailure("telemart");

        assertFalse(breaker.isAvailable("telemart"));
        assertTrue(breaker.isAvailable("priceoye"));
    }
}
