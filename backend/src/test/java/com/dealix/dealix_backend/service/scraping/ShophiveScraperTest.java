
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShophiveScraperTest {

    private ShophiveScraper scraper;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        RestClient.Builder builder = mock(RestClient.Builder.class);
        RestClient restClient = mock(RestClient.class);

        when(builder.build()).thenReturn(restClient);

        scraper = new ShophiveScraper(builder, objectMapper);
    }

    private Object invokePrivate(String method, Object... args) {
        return ReflectionTestUtils.invokeMethod(
                scraper, method, args
        );
    }

    @Test
    void storeCodeShouldReturnShophive() {
        assertEquals("shophive", scraper.storeCode());
    }

    @Test
    void readPriceShouldParseNormalPrice() throws Exception {
        JsonNode node = objectMapper.readTree("45000");

        BigDecimal result = (BigDecimal) invokePrivate("readPrice", node);

        assertEquals(new BigDecimal("45000"), result);
    }

    @Test
    void readPriceShouldParseCommaSeparatedPrice() throws Exception {
        JsonNode node = objectMapper.readTree("\"45,999\"");

        BigDecimal result = (BigDecimal) invokePrivate("readPrice", node);

        assertEquals(new BigDecimal("45999"), result);
    }

    @Test
    void readPriceShouldParsePriceObject() throws Exception {
        JsonNode node = objectMapper.readTree("{\"value\":55000}");

        BigDecimal result = (BigDecimal) invokePrivate("readPrice", node);

        assertEquals(new BigDecimal("55000"), result);
    }

    @Test
    void readPriceShouldReturnZeroForInvalidPrice() throws Exception {
        JsonNode node = objectMapper.readTree("\"invalid\"");

        BigDecimal result = (BigDecimal) invokePrivate("readPrice", node);

        assertEquals(BigDecimal.ZERO, result);
    }

    @Test
    void readPriceShouldRejectZeroAndNegativeValues() throws Exception {
        JsonNode zero = objectMapper.readTree("0");
        JsonNode negative = objectMapper.readTree("-100");

        assertEquals(BigDecimal.ZERO, invokePrivate("readPrice", zero));
        assertEquals(BigDecimal.ZERO, invokePrivate("readPrice", negative));
    }

    @Test
    void isSalableShouldAcceptBooleanTrue() throws Exception {
        JsonNode node = objectMapper.readTree("true");

        assertTrue((boolean) invokePrivate("isSalable", node));
    }

    @Test
    void isSalableShouldRejectBooleanFalse() throws Exception {
        JsonNode node = objectMapper.readTree("false");

        assertFalse((boolean) invokePrivate("isSalable", node));
    }

    @Test
    void isSalableShouldAcceptStringOne() throws Exception {
        JsonNode node = objectMapper.readTree("\"1\"");

        assertTrue((boolean) invokePrivate("isSalable", node));
    }

    @Test
    void isSalableShouldRejectOutOfStockValue() throws Exception {
        JsonNode node = objectMapper.readTree("\"0\"");

        assertFalse((boolean) invokePrivate("isSalable", node));
    }

    @Test
    void validateProductUrlShouldAcceptValidShophiveUrl() {
        String url = "https://www.shophive.com/product-example/";

        String result = (String) invokePrivate("validateProductUrl", url);

        assertEquals(url, result);
    }

    @Test
    void validateProductUrlShouldResolveRelativeUrl() {
        String result = (String) invokePrivate(
                "validateProductUrl", "/product-example/"
        );

        assertEquals(
                "https://www.shophive.com/product-example/",
                result
        );
    }

    @Test
    void validateProductUrlShouldRejectExternalHost() {
        String result = (String) invokePrivate(
                "validateProductUrl", "https://example.com/product"
        );

        assertEquals("", result);
    }

    @Test
    void validateProductUrlShouldRejectHttpUrl() {
        String result = (String) invokePrivate(
                "validateProductUrl", "http://www.shophive.com/product"
        );

        assertEquals("", result);
    }

    @Test
    void validateProductUrlShouldRejectInvalidUrl() {
        String result = (String) invokePrivate(
                "validateProductUrl", "not a valid url"
        );

        assertEquals("", result);
    }

    @Test
    void collectProductsShouldExtractProductObjects() throws Exception {
        String json = """
                {
                  "items": [
                    {
                      "id": 101,
                      "name": "Samsung Phone",
                      "price_info": {"final_price": 50000}
                    },
                    {
                      "id": 102,
                      "name": "Dell Laptop",
                      "price_info": {"final_price": 120000}
                    }
                  ]
                }
                """;

        JsonNode root = objectMapper.readTree(json);
        List<JsonNode> products = new ArrayList<>();

        invokePrivate("collectProducts", root, products);

        assertEquals(2, products.size());
        assertEquals("Samsung Phone", products.get(0).path("name").asText());
        assertEquals("Dell Laptop", products.get(1).path("name").asText());
    }

    @Test
    void collectProductsShouldIgnoreObjectsWithoutPriceInfo() throws Exception {
        String json = """
                {
                  "items": [
                    {"id": 101, "name": "Samsung Phone"}
                  ]
                }
                """;

        JsonNode root = objectMapper.readTree(json);
        List<JsonNode> products = new ArrayList<>();

        invokePrivate("collectProducts", root, products);

        assertTrue(products.isEmpty());
    }

    @Test
    void collectIdsShouldExtractNestedIds() throws Exception {
        String json = """
                {
                  "items": [
                    {"id": 101},
                    {"id": 102}
                  ]
                }
                """;

        JsonNode root = objectMapper.readTree(json);
        List<String> ids = new ArrayList<>();

        invokePrivate("collectIds", root, ids);

        assertEquals(List.of("101", "102"), ids);
    }
}
