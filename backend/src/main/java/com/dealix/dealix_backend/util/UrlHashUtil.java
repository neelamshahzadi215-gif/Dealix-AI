
package com.dealix.dealix_backend.util;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

public final class UrlHashUtil {

    private UrlHashUtil() {
    }

    public static byte[] generateHash(String url) {
        String normalizedUrl = normalizeUrl(url);

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(
                    normalizedUrl.getBytes(StandardCharsets.UTF_8)
            );
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    exception
            );
        }
    }

    public static String normalizeUrl(String url) {
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException("URL cannot be empty");
        }

        try {
            URI uri = URI.create(url.trim()).normalize();

            String scheme = uri.getScheme();
            String host = uri.getHost();

            if (scheme == null || host == null) {
                throw new IllegalArgumentException("Invalid absolute URL");
            }

            String normalizedScheme = scheme.toLowerCase(Locale.ROOT);
            String normalizedHost = host.toLowerCase(Locale.ROOT);

            int port = uri.getPort();

            if ((normalizedScheme.equals("http") && port == 80)
                    || (normalizedScheme.equals("https") && port == 443)) {
                port = -1;
            }

            String path = uri.getRawPath();

            if (path == null || path.isEmpty()) {
                path = "/";
            }

            String query = uri.getRawQuery();

            return normalizedScheme + "://"
                    + normalizedHost
                    + (port == -1 ? "" : ":" + port)
                    + path
                    + (query == null ? "" : "?" + query);

        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid listing URL: " + url,
                    exception
            );
        }
    }
}
