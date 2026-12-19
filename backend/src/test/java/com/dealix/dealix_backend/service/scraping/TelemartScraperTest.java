
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TelemartScraperTest {

    private TeleXUcpClient teleXUcpClient;
    private TelemartScraper scraper;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() throws Exception {
        teleXUcpClient = mock(TeleXUcpClient.class);
        objectMapper = new ObjectMapper();

        scraper = new TelemartScraper(teleXUcpClient);

        Field enabledField =
                TelemartScraper.class.getDeclaredField("enabled");

        enabledField.setAccessible(true);
        enabledField.set(scraper, true);
    }

    @Test
    void shouldMapProductVariantsCorrectly() throws Exception {
        JsonNode response = objectMapper.readTree("""
                {
                  "products": [
                    {
                      "title": "Samsung Galaxy A07",
                      "url": "https://www.telex.pk/products/samsung-galaxy-a07",
                      "variants": [
                        {
                          "id": "variant-101",
                          "title": "4GB/64GB / Black",
                          "price": {
                            "amount": 3814900,
                            "currency": "PKR"
                          },
                          "availability": {
                            "available": true
                          }
                        }
                      ]
                    }
                  ]
                }
                """);

        when(teleXUcpClient.searchCatalog("Samsung Galaxy", 10))
                .thenReturn(response);

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy", List.of(), null, null
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());

        RawOffer offer = offers.get(0);

        assertEquals("variant-101", offer.externalListingId());
        assertEquals(
                "Samsung Galaxy A07 - 4GB/64GB / Black",
                offer.listingTitle()
        );
        assertEquals(
                "https://www.telex.pk/products/samsung-galaxy-a07",
                offer.listingUrl()
        );
        assertEquals(new BigDecimal("38149.00"), offer.price());
        assertEquals("PKR", offer.currency());
        assertEquals("IN_STOCK", offer.availability());
        assertEquals("TeleX", offer.sellerName());
        assertNull(offer.shippingCost());
    }

    @Test
    void shouldMapOutOfStockVariantCorrectly() throws Exception {
        JsonNode response = objectMapper.readTree("""
                {
                  "products": [
                    {
                      "title": "Samsung Galaxy A07",
                      "url": "https://www.telex.pk/products/samsung-galaxy-a07",
                      "variants": [
                        {
                          "id": "variant-102",
                          "title": "4GB/128GB / Black",
                          "price": {
                            "amount": 4444900,
                            "currency": "PKR"
                          },
                          "availability": {
                            "available": false
                          }
                        }
                      ]
                    }
                  ]
                }
                """);

        when(teleXUcpClient.searchCatalog("Samsung Galaxy", 10))
                .thenReturn(response);

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy", List.of(), null, null
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals("OUT_OF_STOCK", offers.get(0).availability());
        assertEquals(new BigDecimal("44449.00"), offers.get(0).price());
    }

    @Test
    void shouldReturnUnknownWhenAvailabilityIsMissing() throws Exception {
        JsonNode response = objectMapper.readTree("""
                {
                  "products": [
                    {
                      "title": "Samsung Galaxy A07",
                      "url": "https://www.telex.pk/products/samsung-galaxy-a07",
                      "variants": [
                        {
                          "id": "variant-103",
                          "title": "6GB/128GB",
                          "price": {
                            "amount": 5294900,
                            "currency": "PKR"
                          }
                        }
                      ]
                    }
                  ]
                }
                """);

        when(teleXUcpClient.searchCatalog("Samsung Galaxy", 10))
                .thenReturn(response);

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy", List.of(), null, null
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals("UNKNOWN", offers.get(0).availability());
    }

    @Test
    void shouldIgnoreDuplicateVariants() throws Exception {
        JsonNode response = objectMapper.readTree("""
                {
                  "products": [
                    {
                      "title": "Samsung Galaxy A07",
                      "url": "https://www.telex.pk/products/samsung-galaxy-a07",
                      "variants": [
                        {
                          "id": "variant-104",
                          "title": "Black",
                          "price": {
                            "amount": 3814900,
                            "currency": "PKR"
                          },
                          "availability": {
                            "available": true
                          }
                        },
                        {
                          "id": "variant-104",
                          "title": "Black Duplicate",
                          "price": {
                            "amount": 3814900,
                            "currency": "PKR"
                          },
                          "availability": {
                            "available": true
                          }
                        }
                      ]
                    }
                  ]
                }
                """);

        when(teleXUcpClient.searchCatalog("Samsung Galaxy", 10))
                .thenReturn(response);

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy", List.of(), null, null
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals("variant-104", offers.get(0).externalListingId());
        assertEquals("Samsung Galaxy A07 - Black", offers.get(0).listingTitle());
    }

    @Test
    void shouldNotCallClientWhenScraperIsDisabled() throws Exception {
        Field enabledField =
                TelemartScraper.class.getDeclaredField("enabled");

        enabledField.setAccessible(true);
        enabledField.set(scraper, false);

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy", List.of(), null, null
        );

        List<RawOffer> offers = scraper.search(query);

        assertTrue(offers.isEmpty());
        verifyNoInteractions(teleXUcpClient);
    }
}
