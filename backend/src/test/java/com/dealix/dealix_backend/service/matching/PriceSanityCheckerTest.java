
package com.dealix.dealix_backend.service.matching;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PriceSanityCheckerTest {

    private PriceSanityChecker checker;

    @BeforeEach
    void setUp() {
        checker = new PriceSanityChecker();
    }

    private BigDecimal price(String value) {
        return new BigDecimal(value);
    }

    @Test
    void shouldAcceptPriceWithinNormalRange() {
        assertTrue(checker.isPriceSane(
                price("200000"),
                List.of(price("180000"), price("200000"), price("220000"))
        ));
    }

    @Test
    void shouldRejectNullCandidatePrice() {
        assertFalse(checker.isPriceSane(
                null,
                List.of(price("200000"))
        ));
    }

    @Test
    void shouldRejectZeroCandidatePrice() {
        assertFalse(checker.isPriceSane(
                price("0"),
                List.of(price("200000"))
        ));
    }

    @Test
    void shouldRejectNegativeCandidatePrice() {
        assertFalse(checker.isPriceSane(
                price("-100"),
                List.of(price("200000"))
        ));
    }

    @Test
    void shouldAcceptPositivePriceWhenExistingPricesAreNull() {
        assertTrue(checker.isPriceSane(
                price("200000"),
                null
        ));
    }

    @Test
    void shouldAcceptPositivePriceWhenExistingPricesAreEmpty() {
        assertTrue(checker.isPriceSane(
                price("200000"),
                List.of()
        ));
    }

    @Test
    void shouldIgnoreNullZeroAndNegativeExistingPrices() {
        assertTrue(checker.isPriceSane(
                price("200000"),
                Arrays.asList(
                        null,
                        price("0"),
                        price("-500"),
                        price("180000"),
                        price("200000"),
                        price("220000")
                )
        ));
    }

    @Test
    void shouldAcceptPriceWhenNoValidExistingPricesRemain() {
        assertTrue(checker.isPriceSane(
                price("200000"),
                Arrays.asList(null, price("0"), price("-100"))
        ));
    }

    @Test
    void shouldCalculateMedianForOddNumberOfPrices() {
        assertTrue(checker.isPriceSane(
                price("200000"),
                List.of(
                        price("100000"),
                        price("200000"),
                        price("300000")
                )
        ));
    }

    @Test
    void shouldCalculateMedianForEvenNumberOfPrices() {
        // Median = (200000 + 300000) / 2 = 250000
        // Allowed range = 100000 to 625000
        assertTrue(checker.isPriceSane(
                price("250000"),
                List.of(
                        price("100000"),
                        price("200000"),
                        price("300000"),
                        price("400000")
                )
        ));
    }

    @Test
    void shouldAcceptPriceAtMinimumBoundary() {
        assertTrue(checker.isPriceSane(
                price("80000"),
                List.of(
                        price("100000"),
                        price("200000"),
                        price("300000")
                )
        ));
    }

    @Test
    void shouldAcceptPriceAtMaximumBoundary() {
        assertTrue(checker.isPriceSane(
                price("500000"),
                List.of(
                        price("100000"),
                        price("200000"),
                        price("300000")
                )
        ));
    }

    @Test
    void shouldRejectPriceBelowMinimumBoundary() {
        assertFalse(checker.isPriceSane(
                price("79999"),
                List.of(
                        price("100000"),
                        price("200000"),
                        price("300000")
                )
        ));
    }

    @Test
    void shouldRejectPriceAboveMaximumBoundary() {
        assertFalse(checker.isPriceSane(
                price("500001"),
                List.of(
                        price("100000"),
                        price("200000"),
                        price("300000")
                )
        ));
    }
}
