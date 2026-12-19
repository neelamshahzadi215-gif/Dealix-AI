
package com.dealix.dealix_backend.service.scraping;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Route;
import com.microsoft.playwright.options.ServiceWorkerPolicy;
import com.microsoft.playwright.options.WaitUntilState;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Component
public class PlaywrightPageFetcher {

    private static final Logger log =
            LoggerFactory.getLogger(PlaywrightPageFetcher.class);

    private static final Set<String> ALLOWED_HOSTS =
            Set.of(
                    "priceoye.pk",
                    "www.priceoye.pk",
                    "mega.pk",
                    "www.mega.pk"
            );

    private static final String USER_AGENT =
            "DealixAI/1.0 (product price comparison)";

    private static final int NAVIGATION_TIMEOUT = 45000;

    public Optional<String> fetchHtml(String url) {

        if (!isAllowedUrl(url)) {
            log.warn("Blocked unsupported scraping URL");
            return Optional.empty();
        }

        try (Playwright playwright = Playwright.create()) {

            log.info("Playwright driver started.");

            Browser browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions()
                            .setHeadless(true)
                            .setTimeout(15000)
                            .setChromiumSandbox(true)
            );

            try {
                log.info("Chromium browser launched.");

                try (BrowserContext context = browser.newContext(
                        new Browser.NewContextOptions()
                                .setUserAgent(USER_AGENT)
                                .setServiceWorkers(ServiceWorkerPolicy.BLOCK)
                                .setAcceptDownloads(false)
                )) {

                    configureRequestBlocking(context);

                    Page page = context.newPage();

                    page.setDefaultNavigationTimeout(
                            NAVIGATION_TIMEOUT
                    );

                    log.info("Navigating to approved scraping URL.");

                    page.navigate(
                            url,
                            new Page.NavigateOptions()
                                    .setWaitUntil(
                                            WaitUntilState.DOMCONTENTLOADED
                                    )
                    );

                    if (!isAllowedUrl(page.url())) {
                        log.warn("Blocked unexpected final navigation URL");
                        return Optional.empty();
                    }

                    String html = page.content();

                    if (html == null || html.isBlank()) {
                        log.warn("Fetched page HTML is empty.");
                        return Optional.empty();
                    }

                    log.info(
                            "HTML successfully fetched. Length: {}",
                            html.length()
                    );

                    return Optional.of(html);
                }

            } finally {
                browser.close();
                log.info("Chromium browser closed.");
            }

        } catch (PlaywrightException | IllegalArgumentException ex) {

            log.error(
                    "Product page fetching failed: {}",
                    ex.getMessage()
            );

            return Optional.empty();
        }
    }

    static void configureRequestBlocking(BrowserContext context) {

        context.route("**/*", route -> {

            String requestUrl = route.request().url();

            if (!isAllowedUrl(requestUrl)) {
                log.warn("Blocked unauthorized browser request");
                route.abort();
                return;
            }

            try {
                // Continue approved requests directly.
                route.resume();

            } catch (PlaywrightException ex) {
                log.warn(
                        "Browser request could not continue: {}",
                        ex.getMessage()
                );
            }
        });
    }

    static boolean isRedirectStatus(int status) {
        return status >= 300 && status < 400;
    }

    public Optional<String> searchProducts(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            log.warn("Search keyword is empty.");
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

    static boolean isAllowedUrl(String url) {

        if (url == null || url.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(url);

            String host = uri.getHost();

            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && ALLOWED_HOSTS.contains(
                            host.toLowerCase(Locale.ROOT)
                    )
                    && uri.getUserInfo() == null
                    && (uri.getPort() == -1 || uri.getPort() == 443);

        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
