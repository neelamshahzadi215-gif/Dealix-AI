
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
@ConditionalOnProperty(
        name = "scraping.stores.priceoye.enabled",
        havingValue = "true"
)
public class PriceOyeScraper implements StoreScraper {

    private static final Logger log =
            LoggerFactory.getLogger(PriceOyeScraper.class);

    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "priceoye.pk",
            "www.priceoye.pk"
    );

    private static final int MAX_PRODUCT_PAGES = 5;

    private final PriceOyeHttpClientFetcher pageFetcher;
    private final ObjectMapper objectMapper;

    @Value("${scraping.stores.priceoye.enabled:false}")
    private boolean enabled;

    public PriceOyeScraper(
            PriceOyeHttpClientFetcher pageFetcher,
            ObjectMapper objectMapper
    ) {
        this.pageFetcher = pageFetcher;
        this.objectMapper = objectMapper;
    }

    @Override
    public String storeCode() {
        return "priceoye";
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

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

            var searchHtml = pageFetcher.searchProducts(keyword);

            if (searchHtml.isEmpty()) {
                log.warn("PriceOye search returned no HTML: {}", keyword);
                return List.of();
            }

            Document searchDocument = Jsoup.parse(searchHtml.get());

            Set<String> productUrls =
                    extractProductUrls(searchDocument);

            if (productUrls.isEmpty()) {
                log.info("No PriceOye product URLs found: {}", keyword);
                return List.of();
            }

            List<RawOffer> offers = new ArrayList<>();

            int pagesProcessed = 0;

            for (String productUrl : productUrls) {

                if (pagesProcessed >= MAX_PRODUCT_PAGES) {
                    break;
                }

                pagesProcessed++;

                var productHtml = pageFetcher.fetchHtml(productUrl);

                if (productHtml.isEmpty()) {
                    continue;
                }

                offers.addAll(
                        extractOffers(productHtml.get(), productUrl)
                );
            }

            log.info(
                    "PriceOye completed. Keyword: {}, Pages: {}, Offers: {}",
                    keyword,
                    pagesProcessed,
                    offers.size()
            );

            return offers;

        } catch (Exception ex) {

            log.error(
                    "PriceOye scraping failed for: {}",
                    keyword,
                    ex
            );

            return List.of();
        }
    }

    private String buildKeyword(SearchQuery query) {

        List<String> parts = new ArrayList<>();

        addPart(parts, query.brand());
        addPart(parts, query.model());

        if (query.specs() != null) {
            query.specs().forEach(spec -> addPart(parts, spec));
        }

        addPart(parts, query.freeText());

        return String.join(" ", parts).trim();
    }

    private void addPart(List<String> parts, String value) {

        if (value != null && !value.isBlank()) {
            parts.add(value.trim());
        }
    }

    private Set<String> extractProductUrls(Document document) {

        // LinkedHashSet preserves the original search-result order.
        Set<String> urls = new LinkedHashSet<>();

        Elements links = document.select("a[href]");

        for (Element link : links) {

            String href = link.absUrl("href");

            if (href.isBlank()) {
                continue;
            }

            try {

                URI uri = URI.create(href);

                String host = uri.getHost();

                if (!"https".equalsIgnoreCase(uri.getScheme())
                        || host == null
                        || !ALLOWED_HOSTS.contains(
                                host.toLowerCase(Locale.ROOT)
                        )
                        || uri.getUserInfo() != null
                        || (uri.getPort() != -1 && uri.getPort() != 443)) {
                    continue;
                }

                String path = uri.getPath();

                if (path == null || path.isBlank()
                        || path.startsWith("/search")) {
                    continue;
                }

                String[] segments = path.split("/");

                if (segments.length >= 4) {

                    String cleanUrl = "https://"
                            + host.toLowerCase(Locale.ROOT)
                            + path;

                    urls.add(cleanUrl);
                }

            } catch (IllegalArgumentException ignored) {
                // Ignore invalid URLs.
            }
        }

        return urls;
    }

    private List<RawOffer> extractOffers(
            String html,
            String productUrl
    ) {

        Document document = Jsoup.parse(html);

        JsonNode productData = findWindowProductData(document);

        if (productData == null) {
            log.debug("Product data not found: {}", productUrl);
            return List.of();
        }

        Element titleElement =
                document.selectFirst(".product-title-text");

        String title = titleElement != null
                ? titleElement.text()
                : document.title();

        List<RawOffer> offers = new ArrayList<>();

        Set<String> processedIds = new HashSet<>();

        JsonNode dataPrices = productData
                .path("product_config")
                .path("dataPrices");

        Iterator<Map.Entry<String, JsonNode>> colors =
                dataPrices.fields();

        while (colors.hasNext()) {

            Map.Entry<String, JsonNode> colorEntry = colors.next();

            String color = colorEntry.getKey();

            Iterator<Map.Entry<String, JsonNode>> sizes =
                    colorEntry.getValue().fields();

            while (sizes.hasNext()) {

                Map.Entry<String, JsonNode> sizeEntry = sizes.next();

                String size = sizeEntry.getKey();

                JsonNode variants = sizeEntry.getValue();

                if (!variants.isArray()) {
                    continue;
                }

                for (JsonNode variant : variants) {

                    RawOffer offer = createOffer(
                            variant,
                            title,
                            color,
                            size,
                            productUrl
                    );

                    if (offer != null
                            && processedIds.add(
                                    offer.externalListingId()
                            )) {
                        offers.add(offer);
                    }
                }
            }
        }

        if (offers.isEmpty()) {

            JsonNode selectedVariants =
                    productData.path("selectedDataprice");

            if (selectedVariants.isArray()) {

                for (JsonNode variant : selectedVariants) {

                    RawOffer offer = createOffer(
                            variant,
                            title,
                            textValue(variant, "product_color"),
                            textValue(variant, "product_size"),
                            productUrl
                    );

                    if (offer != null
                            && processedIds.add(
                                    offer.externalListingId()
                            )) {
                        offers.add(offer);
                    }
                }
            }
        }

        return offers;
    }

    private JsonNode findWindowProductData(Document document) {

        for (Element script : document.select("script")) {

            String content = script.data();

            if (content.isBlank()) {
                content = script.html();
            }

            String json = extractAssignedJson(
                    content,
                    "window.product_data"
            );

            if (json == null) {
                continue;
            }

            try {
                return objectMapper.readTree(json);

            } catch (Exception ex) {
                log.debug("PriceOye JSON parsing failed: {}", ex.getMessage());
            }
        }

        return null;
    }

    private String extractAssignedJson(
            String script,
            String variableName
    ) {

        int marker = script.indexOf(variableName);

        if (marker < 0) {
            return null;
        }

        int start = script.indexOf('{', marker);

        if (start < 0) {
            return null;
        }

        int depth = 0;
        boolean inString = false;
        boolean escaped = false;

        for (int i = start; i < script.length(); i++) {

            char current = script.charAt(i);

            if (inString) {

                if (escaped) {
                    escaped = false;

                } else if (current == '\\') {
                    escaped = true;

                } else if (current == '"') {
                    inString = false;
                }

                continue;
            }

            if (current == '"') {
                inString = true;

            } else if (current == '{') {
                depth++;

            } else if (current == '}') {

                depth--;

                if (depth == 0) {
                    return script.substring(start, i + 1);
                }
            }
        }

        return null;
    }

    private RawOffer createOffer(
            JsonNode variant,
            String title,
            String color,
            String size,
            String productUrl
    ) {

        String productId = textValue(variant, "product_id");
        String flavorId = textValue(variant, "flavor_id");

        BigDecimal price = decimalValue(
                textValue(variant, "product_price")
        );

        if (price == null
                || price.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        if (productId == null || flavorId == null) {
            return null;
        }

        String listingTitle = title;

        if (size != null && !size.isBlank()) {
            listingTitle += " - " + size;
        }

        if (color != null && !color.isBlank()) {
            listingTitle += " - " + color;
        }

        String listingId = productId + ":" + flavorId;

        String availability = normalizeAvailability(
                textValue(variant, "product_availability")
        );

        return new RawOffer(
                listingId,
                listingTitle,
                "PriceOye",
                productUrl,
                price,
                null,
                "PKR",
                availability
        );
    }

    private String textValue(JsonNode node, String field) {

        JsonNode value = node.get(field);

        if (value == null || value.isNull()) {
            return null;
        }

        return value.asText(null);
    }

    private BigDecimal decimalValue(String value) {

        if (value == null || value.isBlank()) {
            return null;
        }

        try {

            return new BigDecimal(
                    value.replace(",", "").trim()
            );

        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String normalizeAvailability(String availability) {

        if (availability == null || availability.isBlank()) {
            return "UNKNOWN";
        }

        String value = availability
                .toLowerCase(Locale.ROOT)
                .replaceAll("[\\s_-]", "");

        if (value.contains("outofstock")) {
            return "OUT_OF_STOCK";
        }

        if (value.contains("instock")) {
            return "IN_STOCK";
        }

        return "UNKNOWN";
    }
}
