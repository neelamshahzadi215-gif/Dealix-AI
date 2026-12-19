
package com.dealix.dealix_backend;

import com.dealix.dealix_backend.service.scraping.PriceOyeHttpClientFetcher;
import com.dealix.dealix_backend.service.scraping.PriceOyeScraper;
import com.dealix.dealix_backend.service.scraping.RawOffer;
import com.dealix.dealix_backend.service.scraping.SearchQuery;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PriceOyeSearchPageTest {

    @Test
    void testCompletePriceOyeSearchFlow() throws Exception {

        System.out.println("\n===== PRICEOYE FULL SEARCH FLOW =====");

        PriceOyeHttpClientFetcher fetcher =
                new PriceOyeHttpClientFetcher();

        PriceOyeScraper scraper = new PriceOyeScraper(
                fetcher,
                new ObjectMapper()
        );

        // Enable scraper only for this test.
        // application.properties remains unchanged.
        Field enabledField = PriceOyeScraper.class
                .getDeclaredField("enabled");

        enabledField.setAccessible(true);
        enabledField.set(scraper, true);

        SearchQuery query = new SearchQuery(
                "Samsung",
                "Galaxy S26",
                List.of(),
                null,
                null
        );

        System.out.println("SEARCH QUERY: Samsung Galaxy S26");

        List<RawOffer> offers = scraper.search(query);

        System.out.println("TOTAL OFFERS: " + offers.size());

        for (RawOffer offer : offers) {

            System.out.println("------------------------------");
            System.out.println("ID: " + offer.externalListingId());
            System.out.println("TITLE: " + offer.listingTitle());
            System.out.println("SELLER: " + offer.sellerName());
            System.out.println("PRICE: " + offer.price());
            System.out.println("CURRENCY: " + offer.currency());
            System.out.println("AVAILABILITY: " + offer.availability());
            System.out.println("URL: " + offer.listingUrl());

            assertNotNull(offer.externalListingId());
            assertNotNull(offer.listingTitle());
            assertNotNull(offer.price());

            assertTrue(
                    offer.price().signum() > 0,
                    "Offer price must be positive."
            );

            assertEquals("PKR", offer.currency());

            assertTrue(
                    offer.listingUrl().startsWith("https://priceoye.pk/"),
                    "Invalid PriceOye product URL."
            );
        }

        System.out.println("===== FULL SEARCH FLOW COMPLETED =====\n");
    }

    @Test
    void testProductUrlOrderingAndDuplicateRemoval() throws Exception {

        System.out.println("\n===== PRICEOYE URL ORDERING TEST =====");

        PriceOyeScraper scraper = new PriceOyeScraper(
                new PriceOyeHttpClientFetcher(),
                new ObjectMapper()
        );

        String html = """
                <html>
                <body>
                    <a href="https://priceoye.pk/mobiles/samsung/product-one">
                        Product One
                    </a>

                    <a href="https://priceoye.pk/mobiles/samsung/product-two">
                        Product Two
                    </a>

                    <a href="https://priceoye.pk/mobiles/samsung/product-one">
                        Product One Duplicate
                    </a>

                    <a href="https://example.com/mobiles/samsung/product-three">
                        External Product
                    </a>

                    <a href="https://priceoye.pk/mobiles/samsung/product-three">
                        Product Three
                    </a>

                    <a href="https://priceoye.pk/mobiles/samsung/product-four">
                        Product Four
                    </a>

                    <a href="https://priceoye.pk/mobiles/samsung/product-five">
                        Product Five
                    </a>

                    <a href="https://priceoye.pk/mobiles/samsung/product-six">
                        Product Six
                    </a>
                </body>
                </html>
                """;

        Document document = Jsoup.parse(
                html,
                "https://priceoye.pk/search?q=test"
        );

        Method method = PriceOyeScraper.class
                .getDeclaredMethod(
                        "extractProductUrls",
                        Document.class
                );

        method.setAccessible(true);

        @SuppressWarnings("unchecked")
        Set<String> extractedUrls =
                (Set<String>) method.invoke(scraper, document);

        List<String> actualUrls =
                new ArrayList<>(extractedUrls);

        List<String> expectedUrls = List.of(
                "https://priceoye.pk/mobiles/samsung/product-one",
                "https://priceoye.pk/mobiles/samsung/product-two",
                "https://priceoye.pk/mobiles/samsung/product-three",
                "https://priceoye.pk/mobiles/samsung/product-four",
                "https://priceoye.pk/mobiles/samsung/product-five",
                "https://priceoye.pk/mobiles/samsung/product-six"
        );

        System.out.println("EXTRACTED URLS:");

        actualUrls.forEach(System.out::println);

        assertEquals(
                expectedUrls,
                actualUrls,
                "Product URL order or duplicate removal is incorrect."
        );

        List<String> firstFiveUrls =
                actualUrls.subList(0, Math.min(5, actualUrls.size()));

        assertEquals(
                expectedUrls.subList(0, 5),
                firstFiveUrls,
                "First five product URLs are not in the expected order."
        );

        System.out.println("TOTAL UNIQUE URLS: " + actualUrls.size());
        System.out.println("FIRST FIVE URLS ORDER VERIFIED.");
        System.out.println("===== URL ORDERING TEST PASSED =====\n");
    }
}
