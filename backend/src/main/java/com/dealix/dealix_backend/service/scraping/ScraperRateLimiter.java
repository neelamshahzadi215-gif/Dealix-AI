
package com.dealix.dealix_backend.service.scraping;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class ScraperRateLimiter {

    private static final long REQUEST_DELAY_MS = 3000;

    private final ConcurrentHashMap<String, AtomicLong> lastRequestTimes =
            new ConcurrentHashMap<>();

    public void waitBeforeRequest(String storeCode) {

        if (storeCode == null || storeCode.isBlank()) {
            throw new IllegalArgumentException("Store code is required");
        }

        AtomicLong lastRequest = lastRequestTimes.computeIfAbsent(
                storeCode,
                key -> new AtomicLong(0)
        );

        synchronized (lastRequest) {

            long currentTime = System.currentTimeMillis();

            long elapsedTime = currentTime - lastRequest.get();

            long remainingDelay = REQUEST_DELAY_MS - elapsedTime;

            if (remainingDelay > 0) {
                try {
                    Thread.sleep(remainingDelay);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(
                            "Scraper request was interrupted",
                            exception
                    );
                }
            }

            lastRequest.set(System.currentTimeMillis());
        }
    }
}
