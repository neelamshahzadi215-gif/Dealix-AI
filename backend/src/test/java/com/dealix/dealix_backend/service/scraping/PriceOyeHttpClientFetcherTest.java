
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PriceOyeHttpClientFetcherTest {

    private static final String BASE_URL =
            "https://priceoye.pk/mobiles/samsung/test-product";

    private HttpClient httpClient;
    private PriceOyeHttpClientFetcher fetcher;

    @BeforeEach
    void setUp() {
        httpClient = mock(HttpClient.class);
        fetcher = new PriceOyeHttpClientFetcher(httpClient);
    }

    @AfterEach
    void clearInterruptStatus() {
        Thread.interrupted();
    }

    @Test
    void shouldFetchHtmlSuccessfully() throws Exception {

        mockResponse(
                200,
                "<html>PriceOye Product</html>",
                BASE_URL
        );

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isPresent());
        assertEquals(
                "<html>PriceOye Product</html>",
                result.get()
        );

        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void shouldRejectInvalidUrlsWithoutSendingRequest() {

        List<String> invalidUrls = List.of(
                "http://priceoye.pk/product",
                "https://example.com/product",
                "https://priceoye.pk.example.com/product",
                "https://user@priceoye.pk/product",
                "https://priceoye.pk:8080/product"
        );

        for (String url : invalidUrls) {
            assertTrue(
                    fetcher.fetchHtml(url).isEmpty(),
                    "URL should be rejected: " + url
            );
        }

        verifyNoInteractions(httpClient);
    }

    @Test
    void shouldReturnEmptyForNullOrBlankUrl() {

        assertTrue(fetcher.fetchHtml(null).isEmpty());
        assertTrue(fetcher.fetchHtml("").isEmpty());
        assertTrue(fetcher.fetchHtml("   ").isEmpty());

        verifyNoInteractions(httpClient);
    }

    @Test
    void shouldReturnEmptyForNonSuccessfulStatus() throws Exception {

        mockResponse(
                404,
                "Not Found",
                BASE_URL
        );

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldRejectEmptyHtmlResponse() throws Exception {

        mockResponse(
                200,
                "   ",
                BASE_URL
        );

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldFollowRelativeRedirect() throws Exception {

        HttpResponse<String> redirect = mock(HttpResponse.class);

        when(redirect.statusCode()).thenReturn(302);

        when(redirect.headers()).thenReturn(
                HttpHeaders.of(
                        Map.of(
                                "Location",
                                List.of("/mobiles/samsung/new-product")
                        ),
                        (name, value) -> true
                )
        );

        when(redirect.uri()).thenReturn(URI.create(BASE_URL));

        String finalUrl =
                "https://priceoye.pk/mobiles/samsung/new-product";

        HttpResponse<String> success = successResponse(
                "<html>Redirected Product</html>",
                finalUrl
        );

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenReturn(redirect, success);

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isPresent());

        assertEquals(
                "<html>Redirected Product</html>",
                result.get()
        );

        verify(httpClient, times(2)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void shouldBlockExternalRedirect() throws Exception {

        HttpResponse<String> redirect = mock(HttpResponse.class);

        when(redirect.statusCode()).thenReturn(302);

        when(redirect.headers()).thenReturn(
                HttpHeaders.of(
                        Map.of(
                                "Location",
                                List.of("https://example.com/product")
                        ),
                        (name, value) -> true
                )
        );

        when(redirect.uri()).thenReturn(URI.create(BASE_URL));

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenReturn(redirect);

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());

        // External redirect must never be requested.
        verify(httpClient, times(1)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void shouldRejectRedirectWithoutLocationHeader() throws Exception {

        HttpResponse<String> redirect = mock(HttpResponse.class);

        when(redirect.statusCode()).thenReturn(301);

        when(redirect.headers()).thenReturn(
                HttpHeaders.of(
                        Map.of(),
                        (name, value) -> true
                )
        );

        when(redirect.uri()).thenReturn(URI.create(BASE_URL));

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenReturn(redirect);

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldStopAfterMaximumRedirects() throws Exception {

        HttpResponse<String> redirect = mock(HttpResponse.class);

        when(redirect.statusCode()).thenReturn(302);

        when(redirect.headers()).thenReturn(
                HttpHeaders.of(
                        Map.of(
                                "Location",
                                List.of("/next-product")
                        ),
                        (name, value) -> true
                )
        );

        when(redirect.uri()).thenReturn(URI.create(BASE_URL));

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenReturn(redirect);

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());

        // Initial request + five allowed redirects.
        verify(httpClient, times(6)).send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        );
    }

    @Test
    void shouldEncodeSearchKeywordCorrectly() throws Exception {

        AtomicReference<HttpRequest> capturedRequest =
                new AtomicReference<>();

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenAnswer(invocation -> {

            HttpRequest request = invocation.getArgument(0);

            capturedRequest.set(request);

            return successResponse(
                    "<html>Search Results</html>",
                    request.uri().toString()
            );
        });

        Optional<String> result =
                fetcher.searchProducts("Samsung Galaxy");

        assertTrue(result.isPresent());

        assertNotNull(capturedRequest.get());

        assertTrue(
                capturedRequest.get()
                        .uri()
                        .toString()
                        .contains("Samsung+Galaxy")
        );
    }

    @Test
    void shouldReturnEmptyForBlankSearchKeyword() {

        assertTrue(fetcher.searchProducts(null).isEmpty());
        assertTrue(fetcher.searchProducts("").isEmpty());
        assertTrue(fetcher.searchProducts("   ").isEmpty());

        verifyNoInteractions(httpClient);
    }

    @Test
    void shouldHandleNetworkException() throws Exception {

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenThrow(
                new IOException("Connection failed")
        );

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldRestoreInterruptStatusWhenRequestIsInterrupted()
            throws Exception {

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenThrow(
                new InterruptedException("Request interrupted")
        );

        Optional<String> result = fetcher.fetchHtml(BASE_URL);

        assertTrue(result.isEmpty());

        assertTrue(
                Thread.currentThread().isInterrupted()
        );
    }

    private void mockResponse(
            int status,
            String body,
            String responseUrl
    ) throws Exception {

        HttpResponse<String> response =
                successResponse(body, responseUrl);

        when(response.statusCode()).thenReturn(status);

        when(httpClient.send(
                any(HttpRequest.class),
                any(HttpResponse.BodyHandler.class)
        )).thenReturn(response);
    }

    private HttpResponse<String> successResponse(
            String body,
            String responseUrl
    ) {

        HttpResponse<String> response =
                mock(HttpResponse.class);

        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(body);
        when(response.uri()).thenReturn(
                URI.create(responseUrl)
        );

        return response;
    }
}
