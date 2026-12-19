package com.dealix.dealix_backend.config;

import com.dealix.dealix_backend.service.scraping.StoreScraperProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(StoreScraperProperties.class)
public class ScrapingConfig {
}