
package com.dealix.dealix_backend;

import com.dealix.dealix_backend.service.scraping.PriceOyeHttpClientFetcher;
import com.dealix.dealix_backend.service.scraping.PriceOyeScraper;
import com.dealix.dealix_backend.service.scraping.RawOffer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PriceOyeScraperTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final PriceOyeScraper scraper = new PriceOyeScraper(
            new PriceOyeHttpClientFetcher(),
            objectMapper
    );

    private static final String PRODUCT_URL =
            "https://priceoye.pk/mobiles/samsung/test-phone";

    // ---------------------------------------------------------
    // 1. EXISTING HTML FIXTURE TEST
    // ---------------------------------------------------------

    @Test
    void testPriceOyeProductHtmlParsing() throws Exception {

        System.out.println("\n===== PRICEOYE SCRAPER PARSER TEST =====");

        String html;

        try (InputStream inputStream = getClass()
                .getResourceAsStream("/priceoye-product.html")) {

            assertNotNull(
                    inputStream,
                    "PriceOye HTML fixture not found."
            );

            html = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }

        assertFalse(html.isBlank());

        List<RawOffer> offers = extractOffers(
                html,
                "https://priceoye.pk/mobiles/samsung/samsung-galaxy-s25-ultra"
        );

        assertEquals(7, offers.size());

        Set<String> listingIds = new HashSet<>();

        for (RawOffer offer : offers) {

            assertNotNull(offer.externalListingId());
            assertNotNull(offer.listingTitle());
            assertNotNull(offer.price());

            assertTrue(
                    offer.price().compareTo(BigDecimal.ZERO) > 0
            );

            assertEquals("PKR", offer.currency());
            assertTrue(listingIds.add(offer.externalListingId()));

            System.out.println(
                    offer.externalListingId()
                            + " | "
                            + offer.listingTitle()
                            + " | "
                            + offer.price()
                            + " | "
                            + offer.availability()
            );
        }

        assertTrue(
                offers.stream().anyMatch(
                        offer -> "OUT_OF_STOCK".equals(offer.availability())
                )
        );

        System.out.println("EXISTING HTML FIXTURE TEST PASSED");
    }

    // ---------------------------------------------------------
    // 2. AVAILABILITY NORMALIZATION TEST
    // ---------------------------------------------------------

    @Test
    void shouldNormalizeDifferentAvailabilityValues() throws Exception {

        ObjectNode root = createProductData();

        ArrayNode variants = getVariantArray(root);

        variants.add(createVariant("100", "1", "25000", "In Stock"));
        variants.add(createVariant("100", "2", "26000", "Out Of Stock"));
        variants.add(createVariant("100", "3", "27000", "Coming Soon"));
        variants.add(createVariant("100", "4", "28000", null));

        List<RawOffer> offers = extractFromJson(root);

        assertEquals(4, offers.size());

        assertEquals("IN_STOCK", offers.get(0).availability());
        assertEquals("OUT_OF_STOCK", offers.get(1).availability());
        assertEquals("UNKNOWN", offers.get(2).availability());
        assertEquals("UNKNOWN", offers.get(3).availability());
    }

    // ---------------------------------------------------------
    // 3. MISSING PRODUCT ID / FLAVOR ID TEST
    // ---------------------------------------------------------

    @Test
    void shouldRejectVariantsWithMissingIds() throws Exception {

        ObjectNode root = createProductData();

        ArrayNode variants = getVariantArray(root);

        ObjectNode missingProductId =
                createVariant("100", "1", "25000", "In Stock");
        missingProductId.remove("product_id");

        ObjectNode missingFlavorId =
                createVariant("100", "2", "26000", "In Stock");
        missingFlavorId.remove("flavor_id");

        ObjectNode validVariant =
                createVariant("100", "3", "27000", "In Stock");

        variants.add(missingProductId);
        variants.add(missingFlavorId);
        variants.add(validVariant);

        List<RawOffer> offers = extractFromJson(root);

        assertEquals(1, offers.size());
        assertEquals("100:3", offers.get(0).externalListingId());
    }

    // ---------------------------------------------------------
    // 4. INVALID PRICE TEST
    // ---------------------------------------------------------

    @Test
    void shouldRejectInvalidZeroAndNegativePrices() throws Exception {

        ObjectNode root = createProductData();

        ArrayNode variants = getVariantArray(root);

        variants.add(createVariant("100", "1", "0", "In Stock"));
        variants.add(createVariant("100", "2", "-500", "In Stock"));
        variants.add(createVariant("100", "3", "invalid", "In Stock"));

        ObjectNode missingPrice =
                createVariant("100", "4", "25000", "In Stock");
        missingPrice.remove("product_price");

        variants.add(missingPrice);

        variants.add(
                createVariant("100", "5", "35,499", "In Stock")
        );

        List<RawOffer> offers = extractFromJson(root);

        assertEquals(1, offers.size());
        assertEquals("100:5", offers.get(0).externalListingId());
        assertEquals(
                new BigDecimal("35499"),
                offers.get(0).price()
        );
    }

    // ---------------------------------------------------------
    // 5. DUPLICATE VARIANT ID TEST
    // ---------------------------------------------------------

    @Test
    void shouldIgnoreDuplicateVariantIds() throws Exception {

        ObjectNode root = createProductData();

        ObjectNode dataPrices = (ObjectNode) root
        .path("product_config")
        .path("dataPrices");

        ArrayNode firstColor = dataPrices
                .putObject("black")
                .putArray("512gb");

        firstColor.add(
                createVariant("100", "1", "25000", "In Stock")
        );

        ArrayNode secondColor = dataPrices
                .putObject("grey")
                .putArray("512gb");

        secondColor.add(
                createVariant("100", "1", "25000", "In Stock")
        );

        secondColor.add(
                createVariant("100", "2", "26000", "In Stock")
        );

        List<RawOffer> offers = extractFromJson(root);

        assertEquals(2, offers.size());

        Set<String> ids = new HashSet<>();

        for (RawOffer offer : offers) {
            assertTrue(
                    ids.add(offer.externalListingId()),
                    "Duplicate listing ID found."
            );
        }
    }

    // ---------------------------------------------------------
    // 6. SELECTED DATA PRICE FALLBACK TEST
    // ---------------------------------------------------------

    @Test
    void shouldUseSelectedDatapriceWhenDataPricesHasNoValidOffers()
            throws Exception {

        ObjectNode root = createProductData();

        root.set(
                "selectedDataprice",
                objectMapper.createArrayNode().add(
                        createVariant(
                                "200",
                                "50",
                                "45000",
                                "In Stock"
                        )
                                .put("product_color", "Black")
                                .put("product_size", "256gb")
                )
        );

        List<RawOffer> offers = extractFromJson(root);

        assertEquals(1, offers.size());

        RawOffer offer = offers.get(0);

        assertEquals("200:50", offer.externalListingId());
        assertEquals(
                new BigDecimal("45000"),
                offer.price()
        );

        assertTrue(offer.listingTitle().contains("Black"));
        assertTrue(offer.listingTitle().contains("256gb"));
        assertEquals("IN_STOCK", offer.availability());
    }

    // ---------------------------------------------------------
    // 7. FALLBACK SHOULD NOT DUPLICATE VALID DATA PRICES
    // ---------------------------------------------------------

    @Test
    void shouldPreferDataPricesWhenValidOffersExist()
            throws Exception {

        ObjectNode root = createProductData();

        getVariantArray(root).add(
                createVariant("300", "1", "55000", "In Stock")
        );

        ArrayNode selected = objectMapper.createArrayNode();

        selected.add(
                createVariant("300", "2", "56000", "In Stock")
        );

        root.set("selectedDataprice", selected);

        List<RawOffer> offers = extractFromJson(root);

        assertEquals(1, offers.size());
        assertEquals("300:1", offers.get(0).externalListingId());
    }

    // ---------------------------------------------------------
    // HELPER METHODS
    // ---------------------------------------------------------

    private ObjectNode createProductData() {

        ObjectNode root = objectMapper.createObjectNode();

        root.putObject("product_config")
                .putObject("dataPrices");

        return root;
    }

    private ArrayNode getVariantArray(ObjectNode root) {

        return root
                .path("product_config")
                .path("dataPrices")
                .withObject("black")
                .putArray("512gb");
    }

    private ObjectNode createVariant(
            String productId,
            String flavorId,
            String price,
            String availability
    ) {

        ObjectNode variant = objectMapper.createObjectNode();

        if (productId != null) {
            variant.put("product_id", productId);
        }

        if (flavorId != null) {
            variant.put("flavor_id", flavorId);
        }

        if (price != null) {
            variant.put("product_price", price);
        }

        if (availability != null) {
            variant.put("product_availability", availability);
        }

        return variant;
    }

    private List<RawOffer> extractFromJson(ObjectNode root)
            throws Exception {

        String json = objectMapper.writeValueAsString(root);

        String html =
                "<html><head><title>Test Phone</title></head>"
                        + "<body>"
                        + "<script>window.product_data = "
                        + json
                        + ";</script>"
                        + "</body></html>";

        return extractOffers(html, PRODUCT_URL);
    }

    @SuppressWarnings("unchecked")
    private List<RawOffer> extractOffers(
            String html,
            String productUrl
    ) throws Exception {

        Method method = PriceOyeScraper.class.getDeclaredMethod(
                "extractOffers",
                String.class,
                String.class
        );

        method.setAccessible(true);

        return (List<RawOffer>) method.invoke(
                scraper,
                html,
                productUrl
        );
    }
}
