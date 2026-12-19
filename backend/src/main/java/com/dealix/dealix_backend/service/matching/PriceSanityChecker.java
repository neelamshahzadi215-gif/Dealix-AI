
package com.dealix.dealix_backend.service.matching;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class PriceSanityChecker {

    private static final BigDecimal MIN_MULTIPLIER =
            new BigDecimal("0.40");

    private static final BigDecimal MAX_MULTIPLIER =
            new BigDecimal("2.50");

    public boolean isPriceSane(
            BigDecimal candidatePrice,
            List<BigDecimal> existingPrices
    ) {

        if (candidatePrice == null
                || candidatePrice.compareTo(BigDecimal.ZERO) <= 0) {
            return false;
        }

        if (existingPrices == null || existingPrices.isEmpty()) {
            return true;
        }

        List<BigDecimal> validPrices = existingPrices.stream()
                .filter(price -> price != null)
                .filter(price -> price.compareTo(BigDecimal.ZERO) > 0)
                .sorted()
                .toList();

        if (validPrices.isEmpty()) {
            return true;
        }

        List<BigDecimal> prices = new ArrayList<>(validPrices);

        Collections.sort(prices);

        int size = prices.size();

        BigDecimal median;

        if (size % 2 == 0) {
            median = prices.get(size / 2 - 1)
                    .add(prices.get(size / 2))
                    .divide(new BigDecimal("2"));
        } else {
            median = prices.get(size / 2);
        }

        BigDecimal minimum =
                median.multiply(MIN_MULTIPLIER);

        BigDecimal maximum =
                median.multiply(MAX_MULTIPLIER);

        return candidatePrice.compareTo(minimum) >= 0
                && candidatePrice.compareTo(maximum) <= 0;
    }
}
