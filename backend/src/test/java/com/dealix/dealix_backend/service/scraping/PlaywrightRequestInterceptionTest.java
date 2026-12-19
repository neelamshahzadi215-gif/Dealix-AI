
package com.dealix.dealix_backend.service.scraping;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PlaywrightRequestInterceptionTest {

    @Test
    void shouldBlockRequestsToUnapprovedHosts() throws Exception {

        AtomicInteger requestCount = new AtomicInteger(0);

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        server.createContext("/", exchange -> {
            requestCount.incrementAndGet();

            byte[] response = "Local server reached".getBytes();

            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });

        server.start();

        try (Playwright playwright = Playwright.create()) {

            Browser browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions()
                            .setHeadless(true)
                            .setChromiumSandbox(true)
            );

            try {
                BrowserContext context = browser.newContext();

                PlaywrightPageFetcher.configureRequestBlocking(context);

                Page page = context.newPage();

                String localUrl = "http://127.0.0.1:"
                        + server.getAddress().getPort() + "/";

                assertThrows(
                        PlaywrightException.class,
                        () -> page.navigate(localUrl)
                );

                assertEquals(
                        0,
                        requestCount.get(),
                        "The unapproved local server must not receive requests."
                );

                context.close();

            } finally {
                browser.close();
            }

        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldRejectUnapprovedRedirectDestinationUrl() throws Exception {

        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        server.start();

        try {
            String localUrl = "http://127.0.0.1:"
                    + server.getAddress().getPort() + "/";

            assertFalse(
                    PlaywrightPageFetcher.isAllowedUrl(localUrl),
                    "HTTP redirect destinations to localhost must be rejected."
            );

        } finally {
            server.stop(0);
        }
    }

    @Test
    void shouldIdentify302AsRedirectResponse() {

        assertTrue(
                PlaywrightPageFetcher.isRedirectStatus(302),
                "HTTP 302 must be identified as a redirect."
        );
    }

    @Test
    void shouldNotIdentify200AsRedirectResponse() {

        assertFalse(
                PlaywrightPageFetcher.isRedirectStatus(200),
                "HTTP 200 must not be identified as a redirect."
        );
    }
}
