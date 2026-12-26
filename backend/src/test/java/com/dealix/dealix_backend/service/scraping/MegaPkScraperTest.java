
package com.dealix.dealix_backend.service.scraping;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MegaPkScraperTest {

    private PlaywrightPageFetcher pageFetcher;
    private MegaPkScraper scraper;

    private static final String PRODUCT_URL =
            "https://www.mega.pk/mobile_products/12345/samsung-galaxy.html";

    @BeforeEach
    void setUp() {
        pageFetcher = mock(PlaywrightPageFetcher.class);
        scraper = new MegaPkScraper(pageFetcher);
    }

    private void enableScraper() {
        ReflectionTestUtils.setField(scraper, "enabled", true);
    }

    private String searchHtml() {
        return "<html><body>"
                + "<div class='image'>"
                + "<div class='wrapper1'>"
                + "<a href='" + PRODUCT_URL + "'>Samsung Galaxy</a>"
                + "</div></div></body></html>";
    }

    private String productHtml(String availabilityText) {
        return """
                <html>
                <head><title>Samsung Galaxy S26</title></head>
                <body>
                    <h1>Samsung Galaxy S26 256GB</h1>
                    <span class="desc-price" content="245000.00">
                        <span id="price">245,000 - PKR</span>
                    </span>
                    <p>%s</p>
                </body>
                </html>
                """.formatted(availabilityText);
    }

    private void mockProductPages(String productHtml) {
        when(pageFetcher.fetchHtml(anyString()))
                .thenReturn(
                        Optional.of(searchHtml()),
                        Optional.of(productHtml)
                );
    }

    @Test
    void storeCodeShouldReturnMega() {
        assertEquals("mega", scraper.storeCode());
    }

    @Test
    void scraperShouldBeDisabledByDefault() {
        assertFalse(scraper.isEnabled());
    }

    @Test
    void disabledScraperShouldNotFetchPages() {
        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of("256GB"), null, null
        );

        assertTrue(scraper.search(query).isEmpty());
        verifyNoInteractions(pageFetcher);
    }

    @Test
    void nullQueryShouldReturnEmptyList() {
        enableScraper();

        assertTrue(scraper.search(null).isEmpty());
        verifyNoInteractions(pageFetcher);
    }

    @Test
    void emptySearchHtmlShouldReturnEmptyList() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of("256GB"), null, null
        );

        when(pageFetcher.fetchHtml(anyString()))
                .thenReturn(Optional.empty());

        assertTrue(scraper.search(query).isEmpty());
        verify(pageFetcher, times(1)).fetchHtml(anyString());
    }

    @Test
    void shouldExtractValidMegaProductOffer() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of("256GB"), null, null
        );

        mockProductPages(productHtml("In Stock"));

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());

        RawOffer offer = offers.get(0);

        assertEquals("12345", offer.externalListingId());
        assertEquals(
                "Samsung Galaxy S26 256GB",
                offer.listingTitle()
        );
        assertEquals("Mega.pk", offer.sellerName());
        assertEquals(PRODUCT_URL, offer.listingUrl());

        assertEquals(
                0,
                new BigDecimal("245000").compareTo(offer.price())
        );

        assertEquals("PKR", offer.currency());
        assertEquals("IN_STOCK", offer.availability());

        verify(pageFetcher, times(2)).fetchHtml(anyString());
    }

    @Test
    void invalidProductUrlsShouldBeRejected() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        String searchHtml = """
                <html><body>
                    <a href="https://evil.com/mobile_products/123/a.html">External</a>
                    <a href="http://www.mega.pk/mobile_products/124/a.html">HTTP</a>
                    <a href="https://www.mega.pk/invalid/125/a.html">Invalid path</a>
                    <div class="image">
                        <div class="wrapper1">
                            <a href="https://www.mega.pk/mobile_products/126/a.html">Valid path</a>
                        </div>
                    </div>
                </body></html>
                """;

        when(pageFetcher.fetchHtml(anyString()))
                .thenReturn(Optional.of(searchHtml));

        assertTrue(scraper.search(query).isEmpty());
        verify(pageFetcher, times(2)).fetchHtml(anyString());
    }

    @Test
    void missingPriceShouldRejectProduct() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        String productHtml = """
                <html>
                <body>
                    <h1>Samsung Galaxy S26</h1>
                    <p>In Stock</p>
                </body>
                </html>
                """;

        mockProductPages(productHtml);

        assertTrue(scraper.search(query).isEmpty());
    }

    @Test
    void outOfStockProductShouldBeIdentified() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        mockProductPages(productHtml("Out of Stock"));

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals(
                "OUT_OF_STOCK",
                offers.get(0).availability()
        );
    }

    @Test
    void unknownAvailabilityShouldBeIdentified() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        mockProductPages(productHtml("Contact seller for details"));

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals(
                "UNKNOWN",
                offers.get(0).availability()
        );
    }

    @Test
    void invalidNaPriceShouldRejectProduct() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        String productHtml = """
                <html>
                <body>
                    <h1>Samsung Galaxy S26</h1>
                    <span class="desc-price" content="N/A">
                        <span id="price">N/A</span>
                    </span>
                    <span class="comp_ipro_price">Rs. N/A</span>
                </body>
                </html>
                """;

        mockProductPages(productHtml);

        assertTrue(scraper.search(query).isEmpty());
    }

    @Test
    void shouldExtractRamAndStorageSpecifications() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Google", "Pixel 10 Pro XL",
                List.of(), null, null
        );

        String productHtml = """
                <html>
                <body>
                    <h1>Google Pixel 10 Pro XL</h1>
                    <span class="desc-price" content="264999.00"></span>

                    <table id="product-specifications">
                        <tr>
                            <td class="ha">RAM</td>
                            <td class="val">16 GB</td>
                        </tr>
                        <tr>
                            <td class="ha">Internal storage space</td>
                            <td class="val">256 GB</td>
                        </tr>
                        <tr>
                            <td class="ha">Camera</td>
                            <td class="val">50 MP</td>
                        </tr>
                    </table>

                    <p>In Stock</p>
                </body>
                </html>
                """;

        mockProductPages(productHtml);

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());

        RawOffer offer = offers.get(0);

        assertEquals("16 GB", offer.specifications().get("ram"));
        assertEquals("256 GB", offer.specifications().get("storage"));
        assertEquals(2, offer.specifications().size());
    }

    @Test
    void shouldReturnEmptySpecificationsWhenTableIsMissing() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Google", "Pixel 10 Pro XL",
                List.of(), null, null
        );

        mockProductPages(productHtml("In Stock"));

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertTrue(offers.get(0).specifications().isEmpty());
    }

    @Test
    void shouldIgnoreUnrelatedSpecificationRows() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Google", "Pixel 10 Pro XL",
                List.of(), null, null
        );

        String productHtml = """
                <html>
                <body>
                    <h1>Google Pixel 10 Pro XL</h1>
                    <span class="desc-price" content="264999.00"></span>

                    <table id="product-specifications">
                        <tr>
                            <td class="ha">Camera</td>
                            <td class="val">50 MP</td>
                        </tr>
                        <tr>
                            <td class="ha">Display</td>
                            <td class="val">6.8 inches</td>
                        </tr>
                    </table>

                    <p>In Stock</p>
                </body>
                </html>
                """;

        mockProductPages(productHtml);

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertTrue(offers.get(0).specifications().isEmpty());
    }

    @Test
    void validComparisonPriceShouldBeExtractedAsFallback() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        String productHtml = """
                <html>
                <body>
                    <h1>Samsung Galaxy S26</h1>
                    <span class="desc-price" content="N/A">
                        <span id="price">N/A</span>
                    </span>
                    <span class="comp_ipro_price">Rs. 245000.00</span>
                </body>
                </html>
                """;

        mockProductPages(productHtml);

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());

        assertEquals(
                0,
                new BigDecimal("245000").compareTo(
                        offers.get(0).price()
                )
        );
    }

    // NEW TEST 1: "Not available" must mean OUT_OF_STOCK.

    @Test
    void notAvailableShouldReturnOutOfStock() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        mockProductPages(productHtml("Product not available"));

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals(
                "OUT_OF_STOCK",
                offers.get(0).availability()
        );
    }

    // NEW TEST 2: Unrelated use of "available" must not mean IN_STOCK.
    // This test is expected to expose the current implementation bug.

    @Test
    void availableWordInUnrelatedTextShouldNotReturnInStock() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        mockProductPages(
                productHtml("More payment options are available")
        );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        assertEquals(
                "UNKNOWN",
                offers.get(0).availability()
        );
    }

    // NEW TEST 3: Duplicate product URLs must be fetched only once.

    @Test
    void duplicateProductUrlsShouldBeRemoved() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        String duplicateSearchHtml = """
                <html><body>
                    <div class="image">
                        <a href="%s">Product one</a>
                    </div>
                    <div class="image">
                        <a href="%s">Product duplicate</a>
                    </div>
                </body></html>
                """.formatted(PRODUCT_URL, PRODUCT_URL);

        when(pageFetcher.fetchHtml(anyString()))
                .thenReturn(
                        Optional.of(duplicateSearchHtml),
                        Optional.of(productHtml("In Stock"))
                );

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());
        verify(pageFetcher, times(2)).fetchHtml(anyString());
    }

    // NEW TEST 4: Visible #price must be used if primary price is invalid.

    @Test
    void shouldUseVisiblePriceWhenPrimaryPriceIsInvalid() {
        enableScraper();

        SearchQuery query = new SearchQuery(
                "Samsung", "Galaxy S26",
                List.of(), null, null
        );

        String productHtml = """
                <html>
                <body>
                    <h1>Samsung Galaxy S26</h1>
                    <span class="desc-price" content="N/A"></span>
                    <span id="price">245,000 - PKR</span>
                    <p>In Stock</p>
                </body>
                </html>
                """;

        mockProductPages(productHtml);

        List<RawOffer> offers = scraper.search(query);

        assertEquals(1, offers.size());

        assertEquals(
                0,
                new BigDecimal("245000").compareTo(
                        offers.get(0).price()
                )
        );
    }
}
