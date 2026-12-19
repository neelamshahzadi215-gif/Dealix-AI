
package com.dealix.dealix_backend;

import com.dealix.dealix_backend.service.scraping.PlaywrightPageFetcher;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceOyeProductDetailTest {

    @Test
    void testSamsungGalaxyS25UltraProductPage() {

        String productUrl =
                "https://priceoye.pk/mobiles/samsung/samsung-galaxy-s25-ultra";

        System.out.println("\n========== PRICEOYE PRODUCT DETAIL TEST ==========");
        System.out.println("Product URL: " + productUrl);

        PlaywrightPageFetcher fetcher = new PlaywrightPageFetcher();

        Optional<String> result = fetcher.fetchHtml(productUrl);

        assertTrue(result.isPresent(),
                "PriceOye product page could not be fetched.");

        Document document = Jsoup.parse(result.get(), productUrl);

        // Product title
        Element heading = document.selectFirst("h1");

        String productTitle = heading != null
                ? heading.text()
                : "Product title not found";

        System.out.println("\nPRODUCT TITLE:");
        System.out.println(productTitle);

        // Browser page title
        System.out.println("\nPAGE TITLE:");
        System.out.println(document.title());

        // Canonical product URL
        Element canonical = document.selectFirst(
                "link[rel=canonical]"
        );

        System.out.println("\nCANONICAL URL:");
        System.out.println(
                canonical != null
                        ? canonical.attr("href")
                        : "Not found"
        );

        // Product description
        Element description = document.selectFirst(
                "meta[name=description]"
        );

        System.out.println("\nMETA DESCRIPTION:");
        System.out.println(
                description != null
                        ? description.attr("content")
                        : "Not found"
        );

        // Inspect product_data JavaScript
        Elements scripts = document.select("script");

        boolean productDataFound = false;

        System.out.println("\nPRODUCT DATA:");

        for (Element script : scripts) {

            String scriptContent = script.data();

            if (scriptContent.isBlank()) {
                scriptContent = script.html();
            }

            int index = scriptContent.indexOf("window.product_data");

            if (index >= 0) {

                productDataFound = true;

                String dataSnippet = scriptContent.substring(index);

                int maxLength = Math.min(
                        dataSnippet.length(),
                        7000
                );

                System.out.println(
                        dataSnippet.substring(0, maxLength)
                );

                break;
            }
        }

        if (!productDataFound) {
            System.out.println(
                    "window.product_data was not found in script tags."
            );
        }

        System.out.println("\n========== TEST COMPLETED ==========\n");
    }
}
