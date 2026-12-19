
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class TelemartScraper implements StoreScraper {

    private final TeleXUcpClient teleXUcpClient;

    @Value("${scraping.stores.telemart.enabled:false}")
    private boolean enabled;

    public TelemartScraper(TeleXUcpClient teleXUcpClient) {
        this.teleXUcpClient = teleXUcpClient;
    }

    @Override
    public String storeCode() {
        return "telemart";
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

        String searchTerm = buildSearchTerm(query);

        if (searchTerm.isBlank()) {
            return List.of();
        }

        // Read-only UCP catalog search.
        JsonNode catalog = teleXUcpClient.searchCatalog(searchTerm, 10);

        JsonNode products = catalog.path("products");

        if (!products.isArray()) {
            throw new IllegalStateException(
                    "TeleX UCP response does not contain a products array."
            );
        }

        Map<String, RawOffer> uniqueOffers = new LinkedHashMap<>();

        for (JsonNode product : products) {

            String productTitle = product.path("title").asText("");
            String productUrl = product.path("url").asText("");

            JsonNode variants = product.path("variants");

            if (!variants.isArray()) {
                continue;
            }

            for (JsonNode variant : variants) {

                RawOffer offer = mapVariant(
                        productTitle,
                        productUrl,
                        variant
                );

                if (offer != null) {
                    uniqueOffers.putIfAbsent(
                            offer.externalListingId(),
                            offer
                    );
                }
            }
        }

        return new ArrayList<>(uniqueOffers.values());
    }

    private RawOffer mapVariant(
            String productTitle,
            String productUrl,
            JsonNode variant
    ) {

        String variantId = variant.path("id").asText("");

        if (variantId.isBlank()) {
            return null;
        }

        if (productTitle.isBlank() || productUrl.isBlank()) {
            return null;
        }

        JsonNode priceNode = variant.path("price");

        if (priceNode.isMissingNode()
                || !priceNode.path("amount").isNumber()) {
            return null;
        }

        String currency = priceNode.path("currency").asText("");

        // Only PKR prices are supported by this integration.
        if (!"PKR".equalsIgnoreCase(currency)) {
            return null;
        }

        BigDecimal price = BigDecimal.valueOf(
                priceNode.path("amount").longValue()
        ).movePointLeft(2);

        String variantTitle = variant.path("title").asText("");

        String listingTitle = productTitle;

        if (!variantTitle.isBlank()
                && !"Default Title".equalsIgnoreCase(variantTitle)) {
            listingTitle = productTitle + " - " + variantTitle;
        }

        String sellerName = variant.path("seller")
                .path("name")
                .asText("");

        if (sellerName.isBlank()) {
            sellerName = "TeleX";
        }

        JsonNode availabilityNode = variant.path("availability");

        String availability = "UNKNOWN";

        if (availabilityNode.has("available")
                && availabilityNode.get("available").isBoolean()) {

            availability = availabilityNode.get("available").asBoolean()
                    ? "IN_STOCK"
                    : "OUT_OF_STOCK";
        }

        return new RawOffer(
                variantId,
                listingTitle,
                sellerName,
                productUrl,
                price,
                null,
                "PKR",
                availability
        );
    }

    private String buildSearchTerm(SearchQuery query) {

        Set<String> terms = new LinkedHashSet<>();

        addTerm(terms, query.brand());
        addTerm(terms, query.model());

        if (query.specs() != null) {
            for (String spec : query.specs()) {
                addTerm(terms, spec);
            }
        }

        addTerm(terms, query.barcode());
        addTerm(terms, query.freeText());

        return String.join(" ", terms);
    }

    private void addTerm(Set<String> terms, String value) {

        if (value != null && !value.isBlank()) {
            terms.add(value.trim());
        }
    }
}
