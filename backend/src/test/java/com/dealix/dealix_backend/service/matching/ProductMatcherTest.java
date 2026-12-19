
package com.dealix.dealix_backend.service.matching;

import com.dealix.dealix_backend.entity.Product;
import com.dealix.dealix_backend.service.scraping.RawOffer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class ProductMatcherTest {

    private ProductMatcher matcher;
    private Product product;

    @BeforeEach
    void setUp() {
        matcher = new ProductMatcher(new TitleNormalizer());

        product = new Product(
                1L,
                "Samsung Galaxy S25 Ultra",
                "Samsung",
                "Galaxy S25 Ultra",
                null,
                null,
                null,
                "ACTIVE"
        );
    }

    private RawOffer createOffer(String title) {
        return new RawOffer(
                "test-123",
                title,
                "Test Seller",
                "https://example.com/product",
                new BigDecimal("300000"),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK"
        );
    }

    private Product createS26Product() {
        return new Product(
                4L,
                "Samsung Galaxy S26",
                "Samsung",
                "Galaxy S26",
                null,
                null,
                null,
                "ACTIVE"
        );
    }

    // Existing S25 Ultra tests

    @Test
    void shouldMatchSameModelWith512GBStorage() {
        assertTrue(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy S25 Ultra 512GB")
        ));
    }

    @Test
    void shouldMatchSameModelWith256GBStorage() {
        assertTrue(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy S25 Ultra 256 GB")
        ));
    }

    @Test
    void shouldMatchSameModelWithDifferentColor() {
        assertTrue(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy S25 Ultra Titanium Blue")
        ));
    }

    @Test
    void shouldRejectDifferentModelS26Ultra() {
        assertFalse(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy S26 Ultra 512GB")
        ));
    }

    @Test
    void shouldRejectDifferentProductFamilyFold() {
        assertFalse(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy Z Fold8 Ultra")
        ));
    }

    @Test
    void shouldRejectDifferentBrand() {
        assertFalse(matcher.isMatch(
                product,
                createOffer("Apple iPhone 16 Pro Max")
        ));
    }

    @Test
    void shouldRejectPhoneCase() {
        assertFalse(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy S25 Ultra Phone Case")
        ));
    }

    @Test
    void shouldRejectNullOffer() {
        assertFalse(matcher.isMatch(product, null));
    }

    @Test
    void shouldRejectS25WhenProductIsS26() {
        Product s26 = new Product(
                1L,
                "Samsung Galaxy S26 Ultra",
                "Samsung",
                "Galaxy S26 Ultra",
                null,
                null,
                null,
                "ACTIVE"
        );

        assertFalse(matcher.isMatch(
                s26,
                createOffer("Samsung Galaxy S25 Ultra 512GB")
        ));
    }

    @Test
    void shouldRejectPhoneTitleContainingAccessoryKeyword() {
        assertFalse(matcher.isMatch(
                product,
                createOffer("Samsung Galaxy S25 Ultra with charger")
        ));
    }

    @Test
    void shouldRejectOfferWithMissingTitle() {
        RawOffer offer = new RawOffer(
                "test-456",
                null,
                "Test Seller",
                "https://example.com/product",
                new BigDecimal("300000"),
                BigDecimal.ZERO,
                "PKR",
                "IN_STOCK"
        );

        assertFalse(matcher.isMatch(product, offer));
    }

    // New Samsung Galaxy S26 matching tests

    @Test
    void shouldMatchBaseSamsungGalaxyS26() {
        assertTrue(matcher.isMatch(
                createS26Product(),
                createOffer("Samsung Galaxy S26 256GB 12GB RAM")
        ));
    }

    @Test
    void shouldRejectS26UltraWhenProductIsBaseS26() {
        assertFalse(matcher.isMatch(
                createS26Product(),
                createOffer("Samsung Galaxy S26 Ultra 256GB")
        ));
    }

    @Test
    void shouldRejectS26FEWhenProductIsBaseS26() {
        assertFalse(matcher.isMatch(
                createS26Product(),
                createOffer("Samsung Galaxy S26 FE 256GB")
        ));
    }

    @Test
    void shouldRejectS26PlusWhenProductIsBaseS26() {
        assertFalse(matcher.isMatch(
                createS26Product(),
                createOffer("Samsung Galaxy S26 Plus 256GB")
        ));
    }

    @Test
    void shouldRejectGalaxyA08WhenProductIsBaseS26() {
        assertFalse(matcher.isMatch(
                createS26Product(),
                createOffer("Samsung Galaxy A08 128GB")
        ));
    }
}
