
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TeleXUcpClientTest {

    private static final String ENDPOINT =
            "https://example.test/api/ucp/mcp";

    private static final String AGENT_PROFILE =
            "https://example.test/agent-profile.json";

    private TeleXUcpClient client;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {

        RestClient.Builder builder = RestClient.builder();

        server = MockRestServiceServer.bindTo(builder).build();

        client = new TeleXUcpClient(
                builder,
                new ObjectMapper(),
                ENDPOINT,
                AGENT_PROFILE
        );
    }

    @Test
    void shouldSendCorrectRequestAndParseStructuredContent() {

        String response = """
                {
                  "jsonrpc": "2.0",
                  "result": {
                    "structuredContent": {
                      "products": [
                        {
                          "title": "Samsung Galaxy A07",
                          "url": "https://www.telex.pk/products/samsung-galaxy-a07",
                          "variants": []
                        }
                      ]
                    }
                  },
                  "id": 1
                }
                """;

        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.jsonrpc").value("2.0"))
                .andExpect(jsonPath("$.method").value("tools/call"))
                .andExpect(jsonPath("$.params.name").value("search_catalog"))
                .andExpect(jsonPath(
                        "$.params.arguments.meta.ucp-agent.profile"
                ).value(AGENT_PROFILE))
                .andExpect(jsonPath(
                        "$.params.arguments.catalog.query"
                ).value("Samsung Galaxy"))
                .andExpect(jsonPath(
                        "$.params.arguments.catalog.pagination.limit"
                ).value(5))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        JsonNode result = client.searchCatalog("Samsung Galaxy", 5);

        assertTrue(result.path("products").isArray());
        assertEquals(
                "Samsung Galaxy A07",
                result.path("products").get(0).path("title").asText()
        );

        server.verify();
    }

    @Test
    void shouldParseJsonFromTextContent() {

        String response = """
                {
                  "jsonrpc": "2.0",
                  "result": {
                    "content": [
                      {
                        "type": "text",
                        "text": "{\\"products\\":[]}"
                      }
                    ]
                  },
                  "id": 1
                }
                """;

        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        JsonNode result = client.searchCatalog("Samsung", 10);

        assertTrue(result.path("products").isArray());
        assertEquals(0, result.path("products").size());

        server.verify();
    }

    @Test
    void shouldThrowExceptionWhenUcpReturnsError() {

        String response = """
                {
                  "jsonrpc": "2.0",
                  "error": {
                    "code": -32602,
                    "message": "Invalid request"
                  },
                  "id": 1
                }
                """;

        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> client.searchCatalog("Samsung", 5)
        );

        assertTrue(exception.getMessage().contains("TeleX UCP error"));

        server.verify();
    }

    @Test
    void shouldThrowExceptionWhenToolReportsError() {

        String response = """
                {
                  "jsonrpc": "2.0",
                  "result": {
                    "isError": true
                  },
                  "id": 1
                }
                """;

        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess(response, MediaType.APPLICATION_JSON));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> client.searchCatalog("Samsung", 5)
        );

        assertTrue(exception.getMessage().contains(
                "unsuccessful catalog request"
        ));

        server.verify();
    }

    @Test
    void shouldRejectEmptySearchQuery() {

        assertThrows(
                IllegalArgumentException.class,
                () -> client.searchCatalog(" ", 5)
        );
    }

    @Test
    void shouldRejectInvalidLimit() {

        assertThrows(
                IllegalArgumentException.class,
                () -> client.searchCatalog("Samsung", 0)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> client.searchCatalog("Samsung", 11)
        );
    }

    @Test
    void shouldRejectMissingAgentProfile() {

        RestClient.Builder builder = RestClient.builder();

        TeleXUcpClient clientWithoutProfile = new TeleXUcpClient(
                builder,
                new ObjectMapper(),
                ENDPOINT,
                ""
        );

        assertThrows(
                IllegalStateException.class,
                () -> clientWithoutProfile.searchCatalog("Samsung", 5)
        );
    }
}
