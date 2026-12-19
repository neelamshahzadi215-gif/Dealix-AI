
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.jsoup.parser.Parser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Component
@ConditionalOnProperty(
        name = "scraping.stores.shophive.enabled",
        havingValue = "true"
)
public class ShophiveScraper implements StoreScraper {

    private static final Logger log =
            LoggerFactory.getLogger(ShophiveScraper.class);

    private static final String BASE_URL =
            "https://www.shophive.com";

    private static final String SEARCH_API =
            BASE_URL + "/rest/en/V1/search";

    private static final String RENDER_API =
            BASE_URL + "/rest/en/V1/products-render-info";

    private static final Set<String> ALLOWED_HOSTS =
            Set.of("shophive.com", "www.shophive.com");

    private static final int PAGE_SIZE = 10;

    @Value("${scraping.stores.shophive.enabled:false}")
    private boolean enabled;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public ShophiveScraper(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper
    ) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
    }

    @Override
    public String storeCode() {
        return "shophive";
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

        String keyword = buildSearchKeyword(query);

        if (keyword.isBlank()) {
            return List.of();
        }

        try {
            List<String> productIds =
                    searchProductIds(keyword);

            if (productIds.isEmpty()) {
                log.info("No Shophive product IDs found.");
                return List.of();
            }

            return fetchProductDetails(productIds);

        } catch (Exception exception) {

            log.error(
                    "Shophive search failed: {}",
                    exception.getMessage()
            );

            return List.of();
        }
    }

    private String buildSearchKeyword(SearchQuery query) {

        List<String> parts = new ArrayList<>();

        addPart(parts, query.brand());
        addPart(parts, query.model());

        if (query.specs() != null) {
            query.specs().forEach(spec ->
                    addPart(parts, spec)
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

    private List<String> searchProductIds(String keyword)
            throws Exception {

        String searchUrl = UriComponentsBuilder
                .fromUriString(SEARCH_API)
                .queryParam(
                        "searchCriteria[requestName]",
                        "quick_search_container"
                )
                .queryParam(
                        "searchCriteria[filterGroups][0][filters][0][field]",
                        "search_term"
                )
                .queryParam(
                        "searchCriteria[filterGroups][0][filters][0][value]",
                        keyword
                )
                .queryParam("searchCriteria[pageSize]", PAGE_SIZE)
                .queryParam("searchCriteria[currentPage]", 1)
                .build()
                .encode()
                .toUriString();

        String response = restClient.get()
                .uri(URI.create(searchUrl))
                .header("Accept", "application/json, application/xml, text/xml")
                .retrieve()
                .body(String.class);

        if (response == null || response.isBlank()) {
            return List.of();
        }

        List<String> ids = new ArrayList<>();

        String trimmed = response.trim();

        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {

            JsonNode root = objectMapper.readTree(trimmed);

            collectIds(root, ids);

        } else {

            var document = Jsoup.parse(
                    response,
                    "",
                    Parser.xmlParser()
            );

            document.select("items item id").forEach(element -> {
                String id = element.text().trim();

                if (!id.isBlank()) {
                    ids.add(id);
                }
            });
        }

        return ids.stream()
                .distinct()
                .limit(PAGE_SIZE)
                .toList();
    }

    private void collectIds(
            JsonNode node,
            List<String> ids
    ) {

        if (node == null) {
            return;
        }

        if (node.isObject()) {

            JsonNode idNode = node.path("id");

            if (!idNode.isMissingNode()
                    && !idNode.isNull()
                    && !idNode.asText().isBlank()) {

                ids.add(idNode.asText().trim());
            }

            node.elements().forEachRemaining(
                    child -> collectIds(child, ids)
            );

        } else if (node.isArray()) {

            node.elements().forEachRemaining(
                    child -> collectIds(child, ids)
            );
        }
    }

    private List<RawOffer> fetchProductDetails(
            List<String> productIds
    ) throws Exception {

        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }

        String ids = String.join(",", productIds);

        String renderUrl = UriComponentsBuilder
                .fromUriString(RENDER_API)
                .queryParam(
                        "searchCriteria[filterGroups][0][filters][0][field]",
                        "entity_id"
                )
                .queryParam(
                        "searchCriteria[filterGroups][0][filters][0][value]",
                        ids
                )
                .queryParam(
                        "searchCriteria[filterGroups][0][filters][0][conditionType]",
                        "in"
                )
                .queryParam("searchCriteria[pageSize]", PAGE_SIZE)
                .queryParam("searchCriteria[currentPage]", 1)
                .queryParam("storeId", 1)
                .queryParam("currencyCode", "PKR")
                .build()
                .encode()
                .toUriString();

        String response = restClient.get()
                .uri(URI.create(renderUrl))
                .header("Accept", "application/json")
                .retrieve()
                .body(String.class);

        if (response == null || response.isBlank()) {
            return List.of();
        }

        JsonNode root = objectMapper.readTree(response);

        List<JsonNode> products = new ArrayList<>();

        collectProducts(root, products);

        Map<String, RawOffer> uniqueOffers =
                new LinkedHashMap<>();

        for (JsonNode product : products) {

            String id = product.path("id").asText("");
            String name = product.path("name").asText("");

            BigDecimal price = readPrice(
                    product.path("price_info").path("final_price")
            );

            boolean inStock = isSalable(
                    product.path("is_salable")
            );

            String listingUrl = validateProductUrl(
                    product.path("url").asText("")
            );

            if (id.isBlank()
                    || name.isBlank()
                    || price.compareTo(BigDecimal.ZERO) <= 0
                    || !inStock
                    || listingUrl.isBlank()) {

                continue;
            }

            String sku = product.path("extension_attributes")
                    .path("sku")
                    .asText(id);

            RawOffer offer = new RawOffer(
                    sku.isBlank() ? id : sku,
                    name,
                    "Shophive",
                    listingUrl,
                    price,
                    null,
                    "PKR",
                    "IN_STOCK"
            );

            uniqueOffers.putIfAbsent(id, offer);
        }

        log.info(
                "Shophive parser extracted {} valid offers.",
                uniqueOffers.size()
        );

        return new ArrayList<>(uniqueOffers.values());
    }

    private void collectProducts(
            JsonNode node,
            List<JsonNode> products
    ) {

        if (node == null) {
            return;
        }

        if (node.isObject()) {

            if (node.hasNonNull("id")
                    && node.hasNonNull("name")
                    && node.has("price_info")) {

                products.add(node);
                return;
            }

            node.elements().forEachRemaining(
                    child -> collectProducts(child, products)
            );

        } else if (node.isArray()) {

            node.elements().forEachRemaining(
                    child -> collectProducts(child, products)
            );
        }
    }

    private BigDecimal readPrice(JsonNode priceNode) {

        if (priceNode == null
                || priceNode.isMissingNode()
                || priceNode.isNull()) {

            return BigDecimal.ZERO;
        }

        if (priceNode.isObject()) {

            if (priceNode.has("value")) {
                return readPrice(priceNode.path("value"));
            }

            if (priceNode.has("amount")) {
                return readPrice(priceNode.path("amount"));
            }

            return BigDecimal.ZERO;
        }

        try {

            String value = priceNode.asText()
                    .replace(",", "")
                    .replace("PKR", "")
                    .replace("Rs.", "")
                    .replace("Rs", "")
                    .trim();

            if (value.isBlank()) {
                return BigDecimal.ZERO;
            }

            BigDecimal price = new BigDecimal(value);

            return price.compareTo(BigDecimal.ZERO) > 0
                    ? price
                    : BigDecimal.ZERO;

        } catch (NumberFormatException exception) {

            return BigDecimal.ZERO;
        }
    }

    private boolean isSalable(JsonNode node) {

        if (node == null
                || node.isMissingNode()
                || node.isNull()) {

            return false;
        }

        if (node.isBoolean()) {
            return node.asBoolean();
        }

        if (node.isNumber()) {
            return node.asInt() == 1;
        }

        String value = node.asText()
                .trim()
                .toLowerCase(Locale.ROOT);

        return value.equals("1")
                || value.equals("true");
    }

    private String validateProductUrl(String productUrl) {

        if (productUrl == null || productUrl.isBlank()) {
            return "";
        }

        try {

            URI uri = URI.create(productUrl.trim());

            URI resolved = uri.isAbsolute()
                    ? uri
                    : URI.create(BASE_URL).resolve(uri);

            String scheme = resolved.getScheme();
            String host = resolved.getHost();

            if (!"https".equalsIgnoreCase(scheme)
                    || host == null
                    || !ALLOWED_HOSTS.contains(
                            host.toLowerCase(Locale.ROOT)
                    )
                    || resolved.getUserInfo() != null) {

                return "";
            }

            return resolved.toString();

        } catch (IllegalArgumentException exception) {

            return "";
        }
    }
}
