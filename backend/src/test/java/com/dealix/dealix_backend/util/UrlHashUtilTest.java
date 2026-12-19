
package com.dealix.dealix_backend.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UrlHashUtilTest {

    @Test
    void shouldGenerateSameHashForEquivalentUrls() {

        String firstUrl =
                "HTTPS://Example.COM:443/a/../product#section";

        String secondUrl =
                "https://example.com/product";

        assertEquals(
                UrlHashUtil.normalizeUrl(firstUrl),
                UrlHashUtil.normalizeUrl(secondUrl)
        );

        assertArrayEquals(
                UrlHashUtil.generateHash(firstUrl),
                UrlHashUtil.generateHash(secondUrl)
        );
    }

    @Test
    void shouldGenerateSha256HashOf32Bytes() {

        byte[] hash = UrlHashUtil.generateHash(
                "https://example.com/product"
        );

        assertNotNull(hash);
        assertEquals(32, hash.length);
    }

    @Test
    void shouldGenerateDifferentHashesForDifferentQueryParameters() {

        String firstUrl =
                "https://example.com/product?variant=128GB";

        String secondUrl =
                "https://example.com/product?variant=256GB";

        assertNotEquals(
                UrlHashUtil.normalizeUrl(firstUrl),
                UrlHashUtil.normalizeUrl(secondUrl)
        );

        assertFalse(
                java.util.Arrays.equals(
                        UrlHashUtil.generateHash(firstUrl),
                        UrlHashUtil.generateHash(secondUrl)
                )
        );
    }

    @Test
    void shouldRejectInvalidUrls() {

        assertThrows(
                IllegalArgumentException.class,
                () -> UrlHashUtil.generateHash("not-a-valid-url")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> UrlHashUtil.generateHash("")
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> UrlHashUtil.generateHash(null)
        );
    }
}
