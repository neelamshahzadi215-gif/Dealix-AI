
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@SpringBootTest
class DarazLiveIntegrationTest {

    @Autowired
    private DarazScraper darazScraper;

    @Test
    void shouldFetchLiveDarazOffersThroughSpringBean() {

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

        ReflectionTestUtils.setField(darazScraper, "enabled", true);

        SearchQuery query = new SearchQuery(
                "Samsung",
                "Galaxy S26",
                List.of("256GB"),
                null,
                null
        );

        List<RawOffer> offers = darazScraper.search(query);

        assertNotNull(offers);
        assertFalse(offers.isEmpty(),
                "Live Daraz API returned no valid offers");

        System.out.println("Live Daraz offers received: " + offers.size());

        for (RawOffer offer : offers) {
            assertNotNull(offer.listingTitle());
            assertNotNull(offer.listingUrl());
            assertNotNull(offer.price());

            System.out.println(
                    "Product: " + offer.listingTitle()
                            + " | Price: " + offer.price()
                            + " | Availability: " + offer.availability()
            );
        }
    }
}
