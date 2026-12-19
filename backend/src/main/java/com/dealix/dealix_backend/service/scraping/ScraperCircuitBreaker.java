
package com.dealix.dealix_backend.service.scraping;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

@Component
public class ScraperCircuitBreaker {

    private static final int FAILURE_THRESHOLD = 3;

    private static final long COOLDOWN_MS = 5 * 60 * 1000;

    private final ConcurrentHashMap<String, StoreFailureState> states =
            new ConcurrentHashMap<>();

    public boolean isAvailable(String storeCode) {

        StoreFailureState state = states.get(storeCode);

        if (state == null) {
            return true;
        }

        synchronized (state) {

            if (state.failures < FAILURE_THRESHOLD) {
                return true;
            }

            long elapsedTime =
                    System.currentTimeMillis() - state.openedAt;

            if (elapsedTime >= COOLDOWN_MS) {
                state.failures = 0;
                state.openedAt = 0;
                return true;
            }

            return false;
        }
    }

    public void recordFailure(String storeCode) {

        StoreFailureState state = states.computeIfAbsent(
                storeCode,
                key -> new StoreFailureState()
        );

        synchronized (state) {

            state.failures++;

            if (state.failures >= FAILURE_THRESHOLD) {
                state.openedAt = System.currentTimeMillis();
            }
        }
    }

    public void recordSuccess(String storeCode) {

        StoreFailureState state = states.get(storeCode);

        if (state != null) {
            synchronized (state) {
                state.failures = 0;
                state.openedAt = 0;
            }
        }
    }

    private static class StoreFailureState {

        private int failures = 0;

        private long openedAt = 0;
    }
}
