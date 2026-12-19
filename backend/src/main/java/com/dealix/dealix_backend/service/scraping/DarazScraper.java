
package com.dealix.dealix_backend.service.scraping;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class DarazScraper implements StoreScraper {

    @Value("${scraping.stores.daraz.enabled:false}")
    private boolean enabled;

    private static final String SEARCH_URL =
            "https://www.daraz.pk/catalog/?q=";

    private static final String USER_AGENT =
            "DealixAI/1.0 (product price comparison)";

    @Override
    public String storeCode() {
        return "daraz";
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public List<RawOffer> search(SearchQuery query) {

        List<RawOffer> offers = new ArrayList<>();

        if (!enabled || query == null) {
            return offers;
        }

        String keyword = buildSearchKeyword(query);

        if (keyword.isBlank()) {
            return offers;
        }

        try {
            Document document = Jsoup.connect(
                            SEARCH_URL + java.net.URLEncoder.encode(
                                    keyword,
                                    java.nio.charset.StandardCharsets.UTF_8
                            ))
                    .userAgent(USER_AGENT)
                    .timeout(10000)
                    .get();

            // Prefer product information from JSON-LD.
            Elements scripts = document.select(
                    "script[type=application/ld+json]"
            );

            for (Element script : scripts) {
                extractJsonLdOffers(script.data(), offers);
            }

            // HTML fallback is intentionally conservative.
            if (offers.isEmpty()) {
                extractHtmlOffers(document, offers);
            }

        } catch (IOException exception) {
            // A failed store must not stop the complete search pipeline.
            return List.of();
        }

        return offers;
    }

    private String buildSearchKeyword(SearchQuery query) {

        List<String> terms = new ArrayList<>();

        if (query.brand() != null && !query.brand().isBlank()) {
            terms.add(query.brand());
        }

        if (query.model() != null && !query.model().isBlank()) {
            terms.add(query.model());
        }

        if (query.specs() != null) {
            terms.addAll(query.specs());
        }

        if (query.freeText() != null && !query.freeText().isBlank()) {
            terms.add(query.freeText());
        }

        if (terms.isEmpty() && query.barcode() != null) {
            terms.add(query.barcode());
        }

        return String.join(" ", terms).trim();
    }

    private void extractJsonLdOffers(
            String json,
            List<RawOffer> offers
    ) {
        // JSON-LD parsing will be added in the next refinement.
        // Do not create incomplete or invented offers.
    }

    private void extractHtmlOffers(
            Document document,
            List<RawOffer> offers
    ) {
        // Daraz page selectors need verification against its current
        // permitted page structure before enabling HTML extraction.
    }
}
