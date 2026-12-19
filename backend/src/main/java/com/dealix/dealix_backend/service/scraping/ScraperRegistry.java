
package com.dealix.dealix_backend.service.scraping;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ScraperRegistry {

    private final Map<String, StoreScraper> scrapers;

    public ScraperRegistry(List<StoreScraper> scraperList) {
        this.scrapers = scraperList.stream()
                .collect(Collectors.toMap(
                        StoreScraper::storeCode,
                        Function.identity()
                ));
    }

    public Optional<StoreScraper> getScraper(String storeCode) {
        return Optional.ofNullable(scrapers.get(storeCode));
    }

    public List<StoreScraper> getEnabledScrapers() {
        return scrapers.values().stream()
                .filter(StoreScraper::isEnabled)
                .toList();
    }
}
