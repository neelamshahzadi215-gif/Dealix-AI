
package com.dealix.dealix_backend.service.scraping;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Component
public class PriceOyeHttpClientFetcher {

    private static final Logger log =
            LoggerFactory.getLogger(PriceOyeHttpClientFetcher.class);

    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "priceoye.pk",
            "www.priceoye.pk"
    );

    private static final String USER_AGENT = "DealixAI/1.0";

    private static final int MAX_REDIRECTS = 5;

    private final HttpClient httpClient;

    // Default constructor used by Spring in production.
    public PriceOyeHttpClientFetcher() {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
    }

    // Constructor injection for automated tests.
    public PriceOyeHttpClientFetcher(HttpClient httpClient) {
        this.httpClient = Objects.requireNonNull(
                httpClient,
                "HttpClient cannot be null"
        );
    }

    public Optional<String> fetchHtml(String url) {

        if (!isAllowedUrl(url)) {
            log.warn("Blocked unsupported PriceOye URL.");
            return Optional.empty();
        }

        try {

            URI currentUri = URI.create(url);

            for (int redirectCount = 0;
                 redirectCount <= MAX_REDIRECTS;
                 redirectCount++) {

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(currentUri)
                        .timeout(Duration.ofSeconds(30))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "text/html")
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(
                        request,
                        HttpResponse.BodyHandlers.ofString()
                );

                int statusCode = response.statusCode();

                // Handle redirects manually.
                if (isRedirect(statusCode)) {

                    if (redirectCount == MAX_REDIRECTS) {
                        log.warn("PriceOye exceeded maximum redirects.");
                        return Optional.empty();
                    }

                    Optional<String> location =
                            response.headers().firstValue("Location");

                    if (location.isEmpty()) {
                        log.warn("PriceOye redirect has no Location header.");
                        return Optional.empty();
                    }

                    URI nextUri = currentUri.resolve(location.get());

                    if (!isAllowedUri(nextUri)) {
                        log.warn(
                                "Blocked redirect to unsupported host: {}",
                                nextUri.getHost()
                        );
                        return Optional.empty();
                    }

                    currentUri = nextUri;
                    continue;
                }

                // Validate the final response destination too.
                if (!isAllowedUri(response.uri())) {
                    log.warn("Blocked response from unsupported destination.");
                    return Optional.empty();
                }

                if (statusCode != 200) {
                    log.warn(
                            "PriceOye returned HTTP status: {}",
                            statusCode
                    );
                    return Optional.empty();
                }

                String body = response.body();

                if (body == null || body.isBlank()) {
                    return Optional.empty();
                }

                log.debug(
                        "PriceOye HTML fetched. Size: {}",
                        body.length()
                );

                return Optional.of(body);
            }

            return Optional.empty();

        } catch (InterruptedException ex) {

            Thread.currentThread().interrupt();

            log.warn("PriceOye request interrupted.");

            return Optional.empty();

        } catch (Exception ex) {

            log.error(
                    "PriceOye HTTP fetching failed: {}",
                    ex.getMessage()
            );

            return Optional.empty();
        }
    }

    public Optional<String> searchProducts(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return Optional.empty();
        }

        String encodedKeyword = URLEncoder.encode(
                keyword.trim(),
                StandardCharsets.UTF_8
        );

        String searchUrl =
                "https://priceoye.pk/search?q=" + encodedKeyword;

        return fetchHtml(searchUrl);
    }

    private boolean isRedirect(int statusCode) {

        return statusCode == 301
                || statusCode == 302
                || statusCode == 303
                || statusCode == 307
                || statusCode == 308;
    }

    private boolean isAllowedUrl(String url) {

        if (url == null || url.isBlank()) {
            return false;
        }

        try {
            return isAllowedUri(URI.create(url));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean isAllowedUri(URI uri) {

        if (uri == null) {
            return false;
        }

        String host = uri.getHost();

        int port = uri.getPort();

        return "https".equalsIgnoreCase(uri.getScheme())
                && host != null
                && ALLOWED_HOSTS.contains(
                        host.toLowerCase(Locale.ROOT)
                )
                && uri.getUserInfo() == null
                && (port == -1 || port == 443);
    }
}
