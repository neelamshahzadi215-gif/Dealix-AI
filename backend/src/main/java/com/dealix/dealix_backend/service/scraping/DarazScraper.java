
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class DarazScraper implements StoreScraper {

    private static final Logger log =
            LoggerFactory.getLogger(DarazScraper.class);

    private static final String API_URL =
            "https://api.apify.com/v2/acts/scrapedo~daraz-scraper/run-sync-get-dataset-items";

    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${scraping.stores.daraz.enabled:false}")
    private boolean enabled;

    @Value("${APIFY_API_TOKEN:}")
    private String apifyToken;

    @Value("${SCRAPE_DO_TOKEN:}")
    private String scrapeDoToken;

    @Value("${scraping.stores.daraz.max-items:5}")
    private int maxItems;

    public DarazScraper(RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.build();
    }

    @Override
    public String storeCode() {
        return "DARAZ";
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public List<RawOffer> search(SearchQuery query) {

        if (!isEnabled() || query == null) {
            return List.of();
        }

        if (apifyToken == null || apifyToken.isBlank()) {
            log.warn("Daraz scraping skipped: Apify API token is not configured.");
            return List.of();
        }

        String keyword = buildSearchKeyword(query);

        if (keyword.isBlank()) {
            return List.of();
        }

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("country", "pk");
        requestBody.put("searchQueries", List.of(keyword));
        requestBody.put("sortBy", "popularity");
        requestBody.put("maxItems", Math.max(1, maxItems));
        requestBody.put("includeDetails", false);

        if (scrapeDoToken != null && !scrapeDoToken.isBlank()) {
            requestBody.put("scrapeDoToken", scrapeDoToken);
        }

        try {
            String responseBody = restClient.post()
                    .uri(API_URL)
                    .header("Authorization", "Bearer " + apifyToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                return List.of();
            }

            JsonNode response = objectMapper.readTree(responseBody);
            return parseOffers(response);

        } catch (RestClientException | java.io.IOException
                 | IllegalArgumentException exception) {

            log.warn(
                    "Daraz Apify request failed for query '{}'. Error type: {}",
                    keyword,
                    exception.getClass().getSimpleName()
            );

            return List.of();
        }
    }

    private List<RawOffer> parseOffers(JsonNode response) {

        List<RawOffer> offers = new ArrayList<>();

        if (response == null || !response.isArray()) {
            log.warn("Daraz returned an invalid dataset response.");
            return offers;
        }

        for (JsonNode item : response) {

            String title = text(item, "title");
            String url = text(item, "url");
            BigDecimal price = decimal(item, "price");

            if (title == null || title.isBlank()
                    || url == null || url.isBlank()
                    || price == null
                    || price.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            String id = text(item, "id");

            if (id == null || id.isBlank()) {
                id = text(item, "skuId");
            }

            if (id == null || id.isBlank()) {
                id = url;
            }

            String availability = "UNKNOWN";
            JsonNode inStock = item.get("inStock");

            if (inStock != null && inStock.isBoolean()) {
                availability = inStock.asBoolean()
                        ? "IN_STOCK"
                        : "OUT_OF_STOCK";
            }

            Map<String, String> specifications = new LinkedHashMap<>();

            add(specifications, item, "brand");
            add(specifications, item, "rating");
            add(specifications, item, "reviewCount");
            add(specifications, item, "soldCount");
            add(specifications, item, "discountPercent");
            add(specifications, item, "originalPrice");
            add(specifications, item, "isSponsored");
            add(specifications, item, "imageUrl");
            add(specifications, item, "images");
            add(specifications, item, "skuId");
            add(specifications, item, "brandId");
            add(specifications, item, "sellerId");
            add(specifications, item, "location");
            add(specifications, item, "badges");
            add(specifications, item, "categoryIds");
            add(specifications, item, "position");
            add(specifications, item, "searchSource");
            add(specifications, item, "scrapedAt");

            String sellerName = text(item, "sellerName");

            if (sellerName == null || sellerName.isBlank()) {
                sellerName = text(item, "seller");
            }

            offers.add(new RawOffer(
                    id,
                    title,
                    sellerName,
                    url,
                    price,
                    null,
                    "PKR",
                    availability,
                    specifications
            ));
        }

        return offers;
    }

    private String buildSearchKeyword(SearchQuery query) {

        List<String> terms = new ArrayList<>();

        if (query.brand() != null && !query.brand().isBlank()) {
            terms.add(query.brand().trim());
        }

        if (query.model() != null && !query.model().isBlank()) {
            terms.add(query.model().trim());
        }

        if (query.specs() != null) {
            query.specs().stream()
                    .filter(spec -> spec != null && !spec.isBlank())
                    .map(String::trim)
                    .forEach(terms::add);
        }

        if (query.freeText() != null && !query.freeText().isBlank()) {
            terms.add(query.freeText().trim());
        }

        if (terms.isEmpty()
                && query.barcode() != null
                && !query.barcode().isBlank()) {
            terms.add(query.barcode().trim());
        }

        return String.join(" ", terms);
    }

    private String text(JsonNode item, String field) {

        JsonNode value = item.get(field);

        if (value == null || value.isNull()) {
            return null;
        }

        String result = value.asText();

        return result == null || result.isBlank()
                ? null
                : result.trim();
    }

    private BigDecimal decimal(JsonNode item, String field) {

        JsonNode value = item.get(field);

        if (value == null || value.isNull()) {
            return null;
        }

        try {
            if (value.isNumber()) {
                return value.decimalValue();
            }

            String text = value.asText();

            if (text == null || text.isBlank()) {
                return null;
            }

            return new BigDecimal(text.trim());

        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void add(
            Map<String, String> specifications,
            JsonNode item,
            String field
    ) {
        JsonNode value = item.get(field);

        if (value != null && !value.isNull()) {
            specifications.put(
                    field,
                    value.isValueNode()
                            ? value.asText()
                            : value.toString()
            );
        }
    }
}
