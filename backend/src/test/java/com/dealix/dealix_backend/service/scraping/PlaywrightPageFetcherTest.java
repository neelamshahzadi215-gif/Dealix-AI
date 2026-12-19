
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlaywrightPageFetcherTest {

    @Test
    void shouldAllowApprovedPriceOyeUrls() {

        List<String> validUrls = List.of(
                "https://priceoye.pk",
                "https://www.priceoye.pk",
                "https://priceoye.pk/mobiles/samsung/test-product",
                "https://www.priceoye.pk/search?q=Samsung",
                "https://priceoye.pk:443/product"
        );

        for (String url : validUrls) {
            assertTrue(
                    PlaywrightPageFetcher.isAllowedUrl(url),
                    "Expected URL to be allowed: " + url
            );
        }
    }

    @Test
    void shouldAllowApprovedMegaPkUrls() {

        List<String> validUrls = List.of(
                "https://mega.pk",
                "https://www.mega.pk",
                "https://www.mega.pk/laptop_products/123/test.html",
                "https://mega.pk:443/product"
        );

        for (String url : validUrls) {
            assertTrue(
                    PlaywrightPageFetcher.isAllowedUrl(url),
                    "Expected URL to be allowed: " + url
            );
        }
    }

    @Test
    void shouldRejectUnsupportedSchemes() {

        List<String> invalidUrls = List.of(
                "http://priceoye.pk/product",
                "ftp://priceoye.pk/product",
                "file:///etc/passwd",
                "javascript:alert(1)"
        );

        for (String url : invalidUrls) {
            assertFalse(
                    PlaywrightPageFetcher.isAllowedUrl(url),
                    "Expected URL to be rejected: " + url
            );
        }
    }

    @Test
    void shouldRejectUntrustedHosts() {

        List<String> invalidUrls = List.of(
                "https://example.com/product",
                "https://google.com",
                "https://priceoye.pk.example.com/product",
                "https://fakepriceoye.pk/product",
                "https://sub.priceoye.pk/product",
                "https://mega.pk.attacker.com/product",
                "https://www.mega.pk.example.com/product"
        );

        for (String url : invalidUrls) {
            assertFalse(
                    PlaywrightPageFetcher.isAllowedUrl(url),
                    "Expected URL to be rejected: " + url
            );
        }
    }

    @Test
    void shouldRejectUrlsContainingUserInfo() {

        List<String> invalidUrls = List.of(
                "https://user@priceoye.pk/product",
                "https://admin:password@mega.pk/product",
                "https://priceoye.pk@evil.com/product"
        );

        for (String url : invalidUrls) {
            assertFalse(
                    PlaywrightPageFetcher.isAllowedUrl(url),
                    "Expected URL to be rejected: " + url
            );
        }
    }

    @Test
    void shouldRejectUnsupportedPorts() {

        List<String> invalidUrls = List.of(
                "https://priceoye.pk:8080/product",
                "https://priceoye.pk:444/product",
                "https://mega.pk:3000/product",
                "https://www.mega.pk:8443/product"
        );

        for (String url : invalidUrls) {
            assertFalse(
                    PlaywrightPageFetcher.isAllowedUrl(url),
                    "Expected URL to be rejected: " + url
            );
        }
    }

    @Test
    void shouldRejectNullBlankAndMalformedUrls() {

        assertFalse(PlaywrightPageFetcher.isAllowedUrl(null));
        assertFalse(PlaywrightPageFetcher.isAllowedUrl(""));
        assertFalse(PlaywrightPageFetcher.isAllowedUrl("   "));
        assertFalse(PlaywrightPageFetcher.isAllowedUrl("not-a-url"));
        assertFalse(PlaywrightPageFetcher.isAllowedUrl("https://"));
        assertFalse(PlaywrightPageFetcher.isAllowedUrl("https:///product"));
    }
}
