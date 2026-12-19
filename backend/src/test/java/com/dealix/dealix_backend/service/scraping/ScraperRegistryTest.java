
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScraperRegistryTest {

    @Test
    void shouldRegisterAllScrapers() {

        StoreScraper telemart = new StoreScraper() {
            @Override
            public String storeCode() {
                return "telemart";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public List<RawOffer> search(SearchQuery query) {
                return List.of();
            }
        };

        ScraperRegistry registry =
                new ScraperRegistry(List.of(telemart));

        assertTrue(registry.getScraper("telemart").isPresent());
        assertEquals(1, registry.getEnabledScrapers().size());
    }

    @Test
    void shouldExcludeDisabledScrapers() {

        StoreScraper telemart = new StoreScraper() {
            @Override
            public String storeCode() {
                return "telemart";
            }

            @Override
            public boolean isEnabled() {
                return false;
            }

            @Override
            public List<RawOffer> search(SearchQuery query) {
                return List.of();
            }
        };

        ScraperRegistry registry =
                new ScraperRegistry(List.of(telemart));

        assertTrue(registry.getScraper("telemart").isPresent());
        assertTrue(registry.getEnabledScrapers().isEmpty());
    }
}
