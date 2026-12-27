
package com.dealix.dealix_backend.service.scraping;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MegaPkScraper implements StoreScraper {

    private static final Logger log =
            LoggerFactory.getLogger(MegaPkScraper.class);

    private static final String BASE_URL = "https://www.mega.pk";

    private static final Pattern PRODUCT_ID_PATTERN =
            Pattern.compile("/(\\d+)/");

    /*
     * Strict price format.
     *
     * Accepted:
     * 319999.00
     * 319,999 - PKR
     * Rs. 319999
     * PKR 319999
     *
     * Rejected:
     * N/A
     * Rs. N/A
     * 256GB
     * Phone numbers
     * Product IDs
     */
    private static final Pattern PRICE_VALUE_PATTERN =
            Pattern.compile(
                    "(?i)^(?:Rs\\.?\\s*|PKR\\s*)?"
                            + "([0-9][0-9,]*(?:\\.\\d{1,2})?)"
                            + "(?:\\s*(?:-\\s*)?(?:PKR|Rs\\.?))?$"
            );

    private final PlaywrightPageFetcher pageFetcher;

    @Value("${scraping.stores.mega.enabled:false}")
    private boolean enabled;

    public MegaPkScraper(PlaywrightPageFetcher pageFetcher) {
        this.pageFetcher = pageFetcher;
    }

    @Override
    public String storeCode() {
        return "mega";
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    // --------------------------------------------------
    // Search Products
    // --------------------------------------------------

    @Override
    public List<RawOffer> search(SearchQuery query) {

        if (!enabled || query == null) {
            return List.of();
        }

        String keyword = buildKeyword(query);

        if (keyword.isBlank()) {
            return List.of();
        }

        try {

            String encodedKeyword = URLEncoder.encode(
                    keyword,
                    StandardCharsets.UTF_8
            );

            String searchUrl = BASE_URL
                    + "/search/"
                    + encodedKeyword
                    + "/";

            var searchHtml = pageFetcher.fetchHtml(searchUrl);

            if (searchHtml.isEmpty()) {
                log.warn(
                        "Mega.pk search returned no HTML for: {}",
                        keyword
                );

                return List.of();
            }

            Document searchDocument =
                    Jsoup.parse(searchHtml.get(), searchUrl);

            Set<String> productUrls =
                    extractProductUrls(searchDocument);

            if (productUrls.isEmpty()) {

                log.info(
                        "No Mega.pk products found for: {}",
                        keyword
                );

                return List.of();
            }

            List<RawOffer> offers = new ArrayList<>();

            for (String productUrl : productUrls) {

                var productHtml =
                        pageFetcher.fetchHtml(productUrl);

                if (productHtml.isEmpty()) {

                    log.warn(
                            "Mega.pk product page returned no HTML: {}",
                            productUrl
                    );

                    continue;
                }

                RawOffer offer = extractOffer(
                        productHtml.get(),
                        productUrl
                );

                if (offer != null) {
                    offers.add(offer);
                }
            }

            log.info(
                    "Mega.pk scraping completed. Keyword: {}, "
                            + "Product URLs: {}, Valid offers: {}",
                    keyword,
                    productUrls.size(),
                    offers.size()
            );

            for (RawOffer offer : offers) {

                log.info(
                        "Mega.pk raw offer: title={}, price={}, "
                                + "url={}, externalId={}",
                        offer.listingTitle(),
                        offer.price(),
                        offer.listingUrl(),
                        offer.externalListingId()
                );
            }

            return offers;

        } catch (Exception ex) {

            log.error(
                    "Mega.pk scraping failed for keyword: {}",
                    keyword,
                    ex
            );

            return List.of();
        }
    }

    // --------------------------------------------------
    // Build Search Keyword
    // --------------------------------------------------

    private String buildKeyword(SearchQuery query) {

        List<String> parts = new ArrayList<>();

        addPart(parts, query.brand());
        addPart(parts, query.model());

        if (query.specs() != null) {
            query.specs().forEach(
                    spec -> addPart(parts, spec)
            );
        }

        addPart(parts, query.freeText());

        return String.join(" ", parts).trim();
    }

    private void addPart(List<String> parts, String value) {

        if (value != null && !value.isBlank()) {
            parts.add(value.trim());
        }
    }

    // --------------------------------------------------
    // Extract Product URLs
    // --------------------------------------------------

    private Set<String> extractProductUrls(Document document) {

        /*
         * LinkedHashSet preserves search result order
         * and automatically removes duplicate URLs.
         */
        Set<String> urls = new LinkedHashSet<>();

        /*
         * Mega.pk product cards use the image container.
         * This avoids collecting unrelated category links.
         */
        Elements links = document.select(".image a[href]");

        for (Element link : links) {

            String href = link.absUrl("href");

            if (href.isBlank()) {
                continue;
            }

            try {

                URI uri = URI.create(href);

                if (!"https".equalsIgnoreCase(uri.getScheme())
                        || uri.getHost() == null
                        || !uri.getHost().equalsIgnoreCase("www.mega.pk")
                        || uri.getUserInfo() != null
                        || (uri.getPort() != -1 && uri.getPort() != 443)) {

                    continue;
                }

                String path = uri.getPath();

                if (path == null || path.isBlank()) {
                    continue;
                }

                /*
                 * Only accept Mega.pk product detail URLs.
                 */
                if (!path.matches(
                        "/[a-zA-Z0-9_-]+_products/\\d+/[^/]+\\.html"
                )) {
                    continue;
                }

                urls.add(BASE_URL + path);

            } catch (IllegalArgumentException ignored) {

                log.debug(
                        "Ignoring invalid Mega.pk product URL: {}",
                        href
                );
            }
        }

        log.debug(
                "Mega.pk product URLs extracted: {}",
                urls.size()
        );

        return urls;
    }

    // --------------------------------------------------
    // Extract Product Information
    // --------------------------------------------------

    private RawOffer extractOffer(
            String html,
            String productUrl
    ) {

        if (html == null || html.isBlank()) {
            return null;
        }

        Document document =
                Jsoup.parse(html, productUrl);

        Element titleElement = document.selectFirst("h1");

        String title = titleElement != null
                ? titleElement.text().trim()
                : document.title();

        if (title == null || title.isBlank()) {

            log.debug(
                    "Mega.pk product skipped: missing title. URL: {}",
                    productUrl
            );

            return null;
        }

        String productId = extractProductId(productUrl);

        if (productId == null) {

            log.debug(
                    "Mega.pk product skipped: invalid product ID. URL: {}",
                    productUrl
            );

            return null;
        }

        BigDecimal price = extractPrice(document);

        /*
         * Never create an offer without a valid price.
         */
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {

            log.debug(
                    "Mega.pk product skipped: no valid price. "
                            + "Title: {}, URL: {}",
                    title,
                    productUrl
            );

            return null;
        }

        String availability = extractAvailability(
                document.text()
        );

        java.util.Map<String, String> specifications =
                extractSpecifications(document);

        return new RawOffer(
                productId,
                title,
                "Mega.pk",
                productUrl,
                price,
                null,
                "PKR",
                availability,
                specifications
        );
    }

    // --------------------------------------------------
    // Extract Product Specifications
    // --------------------------------------------------

    private java.util.Map<String, String> extractSpecifications(
            Document document
    ) {

        java.util.Map<String, String> specifications =
                new java.util.LinkedHashMap<>();

        Elements rows = document.select(
                "#product-specifications tr"
        );

        for (Element row : rows) {

            Element labelElement = row.selectFirst("td.ha");
            Element valueElement = row.selectFirst("td.val");

            if (labelElement == null || valueElement == null) {
                continue;
            }

            String label = labelElement.text()
                    .replaceAll("\\s+", " ")
                    .trim()
                    .toLowerCase(Locale.ROOT);

            String value = valueElement.text()
                    .replaceAll("\\s+", " ")
                    .trim();

            if (label.isBlank() || value.isBlank()) {
                continue;
            }

            if (label.contains("internal storage")) {
                specifications.put("storage", value);
            } else if (label.equals("ram")
                    || label.contains("ram capacity")) {
                specifications.put("ram", value);
            }
        }

        return specifications;
    }

    // --------------------------------------------------
    // Extract Product ID
    // --------------------------------------------------

    private String extractProductId(String productUrl) {

        if (productUrl == null || productUrl.isBlank()) {
            return null;
        }

        Matcher matcher =
                PRODUCT_ID_PATTERN.matcher(productUrl);

        if (matcher.find()) {
            return matcher.group(1);
        }

        return null;
    }

    // --------------------------------------------------
    // Extract Price
    // --------------------------------------------------

    private BigDecimal extractPrice(Document document) {

        /*
         * Priority 1:
         * Mega.pk primary product price attribute.
         *
         * Example:
         * <span class="desc-price" content="319999.00">
         */
        Element descPrice = document.selectFirst(
                "span.desc-price[content]"
        );

        if (descPrice != null) {

            BigDecimal price = parsePrice(
                    descPrice.attr("content")
            );

            if (price != null) {
                return price;
            }
        }

        /*
         * Priority 2:
         * Visible product price.
         *
         * Example:
         * <span id="price">319,999 - PKR</span>
         */
        Element visiblePrice = document.selectFirst("#price");

        if (visiblePrice != null) {

            BigDecimal price = parsePrice(
                    visiblePrice.text()
            );

            if (price != null) {
                return price;
            }
        }

        /*
         * Priority 3:
         * Mega.pk comparison price.
         *
         * Example:
         * <span class="comp_ipro_price">
         *     Rs. 319999.00
         * </span>
         */
        Element comparisonPrice = document.selectFirst(
                ".comp_ipro_price"
        );

        if (comparisonPrice != null) {

            BigDecimal price = parsePrice(
                    comparisonPrice.text()
            );

            if (price != null) {
                return price;
            }
        }

        /*
         * Do not scan the entire page text.
         * It may contain phone numbers, product IDs,
         * specifications and unrelated numbers.
         */
        return null;
    }

    // --------------------------------------------------
    // Parse Price
    // --------------------------------------------------

    private BigDecimal parsePrice(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String cleanedValue = value.trim()
                .replaceAll("\\s+", " ");

        Matcher matcher =
                PRICE_VALUE_PATTERN.matcher(cleanedValue);

        /*
         * Full-string match is important.
         * It prevents extracting random numbers from
         * unrelated text such as N/A or 256GB.
         */
        if (!matcher.matches()) {
            return null;
        }

        String amount = matcher.group(1)
                .replace(",", "");

        try {

            BigDecimal price = new BigDecimal(amount);

            return price.compareTo(BigDecimal.ZERO) > 0
                    ? price
                    : null;

        } catch (NumberFormatException ex) {

            log.debug(
                    "Invalid Mega.pk price value: {}",
                    value
            );

            return null;
        }
    }

    // --------------------------------------------------
    // Extract Availability
    // --------------------------------------------------

    private String extractAvailability(String pageText) {

        if (pageText == null || pageText.isBlank()) {
            return "UNKNOWN";
        }

        String value = pageText.toLowerCase(Locale.ROOT);

        if (value.contains("out of stock")
                || value.contains("sold out")
                || value.contains("not available")) {

            return "OUT_OF_STOCK";
        }

        // Only explicit stock wording confirms availability.
        // Generic "available" may refer to payment options
        // or other unrelated page content.
        if (value.contains("in stock")) {
            return "IN_STOCK";
        }

        return "UNKNOWN";
    }
}
