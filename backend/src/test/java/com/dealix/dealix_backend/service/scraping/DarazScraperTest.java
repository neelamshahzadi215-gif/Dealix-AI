
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DarazScraperTest {

    private static final String API_URL =
            "https://api.apify.com/v2/acts/scrapedo~daraz-scraper/run-sync-get-dataset-items";

    private DarazScraper scraper;
    private ObjectMapper objectMapper;
    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();

        mockServer = MockRestServiceServer.bindTo(builder).build();

        objectMapper = new ObjectMapper();
        scraper = new DarazScraper(builder);
    }

    private Object invokePrivate(String method, Object... args) {
        return ReflectionTestUtils.invokeMethod(
                scraper, method, args
        );
    }

    @Test
    void storeCodeShouldReturnDaraz() {
        assertEquals("DARAZ", scraper.storeCode());
    }

    @Test
    void scraperShouldBeDisabledByDefault() {
        assertFalse(scraper.isEnabled());
    }

    @Test
    void searchShouldReturnEmptyWhenDisabled() {
        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of("256GB"), null, null
        );

        assertTrue(scraper.search(query).isEmpty());
        mockServer.verify();
    }

    @Test
    void searchShouldReturnEmptyWhenApifyTokenIsMissing() {
        ReflectionTestUtils.setField(scraper, "enabled", true);

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of("256GB"), null, null
        );

        assertTrue(scraper.search(query).isEmpty());
        mockServer.verify();
    }

    @Test
    void buildSearchKeywordShouldCombineQueryFields() {
        SearchQuery query = new SearchQuery(
                "Samsung",
                "Galaxy S26",
                List.of("256GB", "12GB RAM"),
                null,
                "Android phone"
        );

        String result = (String) invokePrivate(
                "buildSearchKeyword", query
        );

        assertEquals(
                "Samsung Galaxy S26 256GB 12GB RAM Android phone",
                result
        );
    }

    @Test
    void buildSearchKeywordShouldUseBarcodeWhenOtherFieldsAreEmpty() {
        SearchQuery query = new SearchQuery(
                null, null, List.of(),
                "123456789", null
        );

        String result = (String) invokePrivate(
                "buildSearchKeyword", query
        );

        assertEquals("123456789", result);
    }

    @Test
    void parseOffersShouldExtractValidDarazProduct() throws Exception {
        String json = """
                [
                  {
                    "id": "12345",
                    "title": "Samsung Galaxy S26 256GB",
                    "sellerName": "Test Seller",
                    "url": "https://www.daraz.pk/products/samsung-s26",
                    "price": 283999,
                    "currency": "PKR",
                    "inStock": true,
                    "brand": "Samsung",
                    "rating": 4.8,
                    "reviewCount": 25
                  }
                ]
                """;

        JsonNode response = objectMapper.readTree(json);

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertEquals(1, offers.size());

        RawOffer offer = offers.get(0);

        assertEquals("12345", offer.externalListingId());
        assertEquals("Samsung Galaxy S26 256GB", offer.listingTitle());
        assertEquals("Test Seller", offer.sellerName());
        assertEquals(
                "https://www.daraz.pk/products/samsung-s26",
                offer.listingUrl()
        );
        assertEquals(new BigDecimal("283999"), offer.price());
        assertEquals("PKR", offer.currency());
        assertEquals("IN_STOCK", offer.availability());

        assertEquals("Samsung", offer.specifications().get("brand"));
        assertEquals("4.8", offer.specifications().get("rating"));
        assertEquals("25", offer.specifications().get("reviewCount"));
    }

    @Test
    void parseOffersShouldUseSkuIdWhenProductIdIsMissing() throws Exception {
        String json = """
                [
                  {
                    "skuId": "SKU-100",
                    "title": "Samsung Galaxy S26",
                    "url": "https://www.daraz.pk/products/s26",
                    "price": 250000,
                    "currency": "PKR",
                    "inStock": true
                  }
                ]
                """;

        JsonNode response = objectMapper.readTree(json);

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertEquals(1, offers.size());
        assertEquals("SKU-100", offers.get(0).externalListingId());
    }

    @Test
    void parseOffersShouldUseUrlWhenIdsAreMissing() throws Exception {
        String json = """
                [
                  {
                    "title": "Samsung Galaxy S26",
                    "url": "https://www.daraz.pk/products/s26",
                    "price": 250000,
                    "currency": "PKR",
                    "inStock": true
                  }
                ]
                """;

        JsonNode response = objectMapper.readTree(json);

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertEquals(1, offers.size());
        assertEquals(
                "https://www.daraz.pk/products/s26",
                offers.get(0).externalListingId()
        );
    }

    @Test
    void parseOffersShouldRejectProductsWithMissingRequiredFields()
            throws Exception {

        String json = """
                [
                  {
                    "title": "Missing Price",
                    "url": "https://www.daraz.pk/products/1"
                  },
                  {
                    "price": 250000,
                    "url": "https://www.daraz.pk/products/2"
                  },
                  {
                    "title": "Missing URL",
                    "price": 250000
                  },
                  {
                    "title": "Invalid Price",
                    "price": "invalid",
                    "url": "https://www.daraz.pk/products/4"
                  },
                  {
                    "title": "Zero Price",
                    "price": 0,
                    "url": "https://www.daraz.pk/products/5"
                  }
                ]
                """;

        JsonNode response = objectMapper.readTree(json);

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertTrue(offers.isEmpty());
    }

    @Test
    void parseOffersShouldReturnEmptyForNonArrayResponse() throws Exception {
        JsonNode response = objectMapper.readTree(
                "{\"message\":\"invalid response\"}"
        );

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertTrue(offers.isEmpty());
    }

    @Test
    void parseOffersShouldMarkOutOfStockProduct() throws Exception {
        String json = """
                [
                  {
                    "id": "S26-OUT",
                    "title": "Samsung Galaxy S26",
                    "url": "https://www.daraz.pk/products/s26",
                    "price": 250000,
                    "currency": "PKR",
                    "inStock": false
                  }
                ]
                """;

        JsonNode response = objectMapper.readTree(json);

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertEquals(1, offers.size());
        assertEquals("OUT_OF_STOCK", offers.get(0).availability());
    }

    @Test
    void parseOffersShouldMarkAvailabilityUnknownWhenInStockIsMissing()
            throws Exception {

        String json = """
                [
                  {
                    "id": "S26-UNKNOWN",
                    "title": "Samsung Galaxy S26",
                    "url": "https://www.daraz.pk/products/s26",
                    "price": 250000,
                    "currency": "PKR"
                  }
                ]
                """;

        JsonNode response = objectMapper.readTree(json);

        @SuppressWarnings("unchecked")
        List<RawOffer> offers =
                (List<RawOffer>) invokePrivate("parseOffers", response);

        assertEquals(1, offers.size());
        assertEquals("UNKNOWN", offers.get(0).availability());
    }

    @Test
    void searchShouldSendCorrectApifyHttpRequest() {
        ReflectionTestUtils.setField(scraper, "enabled", true);
        ReflectionTestUtils.setField(scraper, "apifyToken", "test-apify-token");
        ReflectionTestUtils.setField(scraper, "scrapeDoToken", "test-scrape-token");
        ReflectionTestUtils.setField(scraper, "maxItems", 5);

        mockServer.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(
                        "Authorization", "Bearer test-apify-token"
                ))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.country").value("pk"))
                .andExpect(jsonPath("$.includeDetails").value(false))
                .andExpect(jsonPath("$.maxItems").value(5))
                .andExpect(jsonPath("$.searchQueries[0]")
                        .value("Samsung Galaxy S26 256GB"))
                .andExpect(jsonPath("$.sortBy").value("popularity"))
                .andExpect(jsonPath("$.scrapeDoToken")
                        .value("test-scrape-token"))
                .andRespond(withSuccess("""
                        [
                          {
                            "id": "TEST-123",
                            "title": "Samsung Galaxy S26 256GB",
                            "url": "https://www.daraz.pk/products/test-123",
                            "price": 283999,
                            "currency": "PKR",
                            "inStock": true
                          }
                        ]
                        """, MediaType.APPLICATION_JSON));

        SearchQuery query = new SearchQuery(
                "Samsung",
                "Galaxy S26",
                List.of("256GB"),
                null,
                null
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals("TEST-123", offers.get(0).externalListingId());
        assertEquals(new BigDecimal("283999"), offers.get(0).price());

        mockServer.verify();
    }

    @Test
    void searchShouldReturnEmptyWhenApifyServerReturnsError() {
        ReflectionTestUtils.setField(scraper, "enabled", true);
        ReflectionTestUtils.setField(scraper, "apifyToken", "test-apify-token");

        mockServer.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of("256GB"), null, null
        );

        assertTrue(scraper.search(query).isEmpty());

        mockServer.verify();
    }
}
