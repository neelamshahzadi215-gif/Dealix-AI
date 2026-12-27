package com.dealix.dealix_backend;

import com.dealix.dealix_backend.service.scraping.ScraperRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class DealixBackendApplicationTests {

    @Autowired
    private ScraperRegistry scraperRegistry;

    @Test
    void contextLoads() {
    }

    @Test
    void darazScraperShouldBeRegisteredAndDisabledByDefault() {
        assertTrue(scraperRegistry.getScraper("DARAZ").isPresent());

        assertFalse(
                scraperRegistry.getScraper("DARAZ")
                        .orElseThrow()
                        .isEnabled()
        );
    }
}