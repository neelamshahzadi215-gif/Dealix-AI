package com.dealix.dealix_backend.service.scraping;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "scraping.stores")
public record StoreScraperProperties(
        StoreSettings daraz,
        StoreSettings priceoye,
        StoreSettings telemart,
        StoreSettings mega,
        StoreSettings shophive
) {
    public record StoreSettings(boolean enabled) {
    }
}