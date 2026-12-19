
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ShophiveScraperFlowTest {

    private ShophiveScraper scraper;
    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();

        mockServer = MockRestServiceServer.bindTo(builder).build();

        scraper = new ShophiveScraper(
                builder,
                new ObjectMapper()
        );

        // Enable scraper only inside this test.
        ReflectionTestUtils.setField(scraper, "enabled", true);
    }

    @Test
    void searchShouldFetchAndReturnValidProduct() {

        String searchResponse = """
                {
                  "items": [
                    {
                      "id": 101
                    }
                  ],
                  "total_count": 1
                }
                """;

        String productResponse = """
                {
                  "items": [
                    {
                      "id": 101,
                      "name": "Samsung Galaxy S25",
                      "price_info": {
                        "final_price": 250000
                      },
                      "is_salable": true,
                      "url": "/samsung-galaxy-s25/",
                      "extension_attributes": {
                        "sku": "SAMSUNG-S25"
                      }
                    }
                  ]
                }
                """;

        mockServer.expect(
                requestTo(startsWith(
                        "https://www.shophive.com/rest/en/V1/search?"
                ))
        ).andRespond(
                withSuccess(searchResponse, MediaType.APPLICATION_JSON)
        );

        mockServer.expect(
                requestTo(startsWith(
                        "https://www.shophive.com/rest/en/V1/products-render-info?"
                ))
        ).andRespond(
                withSuccess(productResponse, MediaType.APPLICATION_JSON)
        );

        SearchQuery query = new SearchQuery(
                "Samsung",
                "Galaxy S25",
                List.of(),
                null,
                null
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());

        RawOffer offer = offers.get(0);

        assertEquals("SAMSUNG-S25", offer.externalListingId());
        assertEquals("Samsung Galaxy S25", offer.listingTitle());
        assertEquals("Shophive", offer.sellerName());

        assertEquals(
                "https://www.shophive.com/samsung-galaxy-s25/",
                offer.listingUrl()
        );

        assertEquals(new BigDecimal("250000"), offer.price());
        assertEquals("PKR", offer.currency());
        assertEquals("IN_STOCK", offer.availability());

        mockServer.verify();
    }

    @Test
    void searchShouldReturnEmptyWhenSearchResponseHasNoProducts() {

        String searchResponse = """
                {
                  "items": [],
                  "total_count": 0
                }
                """;

        mockServer.expect(
                requestTo(startsWith(
                        "https://www.shophive.com/rest/en/V1/search?"
                ))
        ).andRespond(
                withSuccess(searchResponse, MediaType.APPLICATION_JSON)
        );

        SearchQuery query = new SearchQuery(
                "Unknown",
                "Product",
                List.of(),
                null,
                null
        );

        List<RawOffer> offers = scraper.search(query);

        assertTrue(offers.isEmpty());

        mockServer.verify();
    }

    @Test
    void searchShouldIgnoreOutOfStockProducts() {

        String searchResponse = """
                {
                  "items": [
                    {"id": 101}
                  ]
                }
                """;

        String productResponse = """
                {
                  "items": [
                    {
                      "id": 101,
                      "name": "Samsung Galaxy S25",
                      "price_info": {
                        "final_price": 250000
                      },
                      "is_salable": false,
                      "url": "/samsung-galaxy-s25/"
                    }
                  ]
                }
                """;

        mockServer.expect(
                requestTo(startsWith(
                        "https://www.shophive.com/rest/en/V1/search?"
                ))
        ).andRespond(
                withSuccess(searchResponse, MediaType.APPLICATION_JSON)
        );

        mockServer.expect(
                requestTo(startsWith(
                        "https://www.shophive.com/rest/en/V1/products-render-info?"
                ))
        ).andRespond(
                withSuccess(productResponse, MediaType.APPLICATION_JSON)
        );

        SearchQuery query = new SearchQuery(
                "Samsung",
                "Galaxy S25",
                List.of(),
                null,
                null
        );

        List<RawOffer> offers = scraper.search(query);

        assertTrue(offers.isEmpty());

        mockServer.verify();
    }
}
