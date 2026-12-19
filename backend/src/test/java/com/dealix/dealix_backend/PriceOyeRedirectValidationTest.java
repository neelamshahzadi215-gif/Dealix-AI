
package com.dealix.dealix_backend;

import com.dealix.dealix_backend.service.scraping.PriceOyeHttpClientFetcher;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.*;

class PriceOyeRedirectValidationTest {

    private final PriceOyeHttpClientFetcher fetcher =
            new PriceOyeHttpClientFetcher();

    private boolean isAllowedUrl(String url) throws Exception {

        Method method = PriceOyeHttpClientFetcher.class
                .getDeclaredMethod("isAllowedUrl", String.class);

        method.setAccessible(true);

        return (boolean) method.invoke(fetcher, url);
    }

    private boolean isAllowedUri(URI uri) throws Exception {

        Method method = PriceOyeHttpClientFetcher.class
                .getDeclaredMethod("isAllowedUri", URI.class);

        method.setAccessible(true);

        return (boolean) method.invoke(fetcher, uri);
    }

    private boolean isRedirect(int statusCode) throws Exception {

        Method method = PriceOyeHttpClientFetcher.class
                .getDeclaredMethod("isRedirect", int.class);

        method.setAccessible(true);

        return (boolean) method.invoke(fetcher, statusCode);
    }

    @Test
    void shouldAllowOfficialPriceOyeUrls() throws Exception {

        assertTrue(isAllowedUrl(
                "https://priceoye.pk/mobiles/samsung"
        ));

        assertTrue(isAllowedUrl(
                "https://www.priceoye.pk/mobiles/samsung"
        ));
    }

    @Test
    void shouldRejectExternalDomains() throws Exception {

        assertFalse(isAllowedUrl(
                "https://example.com/product"
        ));

        assertFalse(isAllowedUrl(
                "https://priceoye.pk.example.com/product"
        ));
    }

    @Test
    void shouldRejectNonHttpsUrls() throws Exception {

        assertFalse(isAllowedUrl(
                "http://priceoye.pk/product"
        ));
    }

    @Test
    void shouldRejectUrlsWithUserInfo() throws Exception {

        assertFalse(isAllowedUrl(
                "https://user:password@priceoye.pk/product"
        ));
    }

    @Test
    void shouldRejectUnapprovedPorts() throws Exception {

        assertFalse(isAllowedUrl(
                "https://priceoye.pk:8080/product"
        ));

        assertTrue(isAllowedUrl(
                "https://priceoye.pk:443/product"
        ));
    }

    @Test
    void shouldRejectInvalidAndEmptyUrls() throws Exception {

        assertFalse(isAllowedUrl(null));

        assertFalse(isAllowedUrl(""));

        assertFalse(isAllowedUrl("not-a-valid-url"));
    }

    @Test
    void shouldValidateResolvedRedirectUris() throws Exception {

        URI allowedRedirect = URI.create(
                "https://www.priceoye.pk/product"
        );

        URI blockedRedirect = URI.create(
                "https://example.com/product"
        );

        assertTrue(isAllowedUri(allowedRedirect));

        assertFalse(isAllowedUri(blockedRedirect));
    }

    @Test
    void shouldRecognizeSupportedRedirectStatusCodes() throws Exception {

        assertTrue(isRedirect(301));
        assertTrue(isRedirect(302));
        assertTrue(isRedirect(303));
        assertTrue(isRedirect(307));
        assertTrue(isRedirect(308));

        assertFalse(isRedirect(200));
        assertFalse(isRedirect(404));
        assertFalse(isRedirect(500));
    }
}
