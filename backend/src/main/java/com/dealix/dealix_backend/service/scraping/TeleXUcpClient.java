
package com.dealix.dealix_backend.service.scraping;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class TeleXUcpClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String endpoint;
    private final String agentProfile;

    private final AtomicLong requestId = new AtomicLong(1);

    public TeleXUcpClient(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${scraping.stores.telemart.ucp.endpoint:https://jcis1w-wp.myshopify.com/api/ucp/mcp}")
            String endpoint,
            @Value("${scraping.stores.telemart.ucp.agent-profile:}")
            String agentProfile
    ) {
        this.restClient = restClientBuilder.build();
        this.objectMapper = objectMapper;
        this.endpoint = endpoint;
        this.agentProfile = agentProfile;
    }

    public JsonNode searchCatalog(String query, int limit) {

        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Search query cannot be empty.");
        }

        if (limit < 1 || limit > 10) {
            throw new IllegalArgumentException(
                    "Catalog search limit must be between 1 and 10."
            );
        }

        if (agentProfile == null || agentProfile.isBlank()) {
            throw new IllegalStateException(
                    "TeleX UCP agent profile is not configured."
            );
        }

        Map<String, Object> meta = Map.of(
                "ucp-agent", Map.of("profile", agentProfile)
        );

        Map<String, Object> context = Map.of(
                "address_country", "PK",
                "currency", "PKR",
                "language", "en-PK"
        );

        Map<String, Object> pagination = Map.of(
                "limit", limit
        );

        Map<String, Object> catalog = Map.of(
                "query", query,
                "context", context,
                "pagination", pagination
        );

        Map<String, Object> arguments = Map.of(
                "meta", meta,
                "catalog", catalog
        );

        Map<String, Object> params = Map.of(
                "name", "search_catalog",
                "arguments", arguments
        );

        Map<String, Object> request = new LinkedHashMap<>();
        request.put("jsonrpc", "2.0");
        request.put("method", "tools/call");
        request.put("params", params);
        request.put("id", requestId.getAndIncrement());

        try {
            String responseBody = restClient.post()
                    .uri(endpoint)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                throw new IllegalStateException(
                        "TeleX UCP returned an empty response."
                );
            }

            JsonNode response;

            try {
                response = objectMapper.readTree(responseBody);
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "Unable to parse TeleX UCP response JSON.",
                        exception
                );
            }

            return extractCatalogResult(response);

        } catch (RestClientException exception) {
            throw new IllegalStateException(
                    "TeleX UCP catalog request failed: " + exception.getMessage(),
                    exception
            );
        }
    }

    private JsonNode extractCatalogResult(JsonNode response) {

        if (response == null || response.isNull()) {
            throw new IllegalStateException(
                    "TeleX UCP returned an empty response."
            );
        }

        if (response.has("error")) {
            throw new IllegalStateException(
                    "TeleX UCP error: " + response.get("error")
            );
        }

        JsonNode result = response.path("result");

        if (result.isMissingNode() || result.isNull()) {
            throw new IllegalStateException(
                    "TeleX UCP response does not contain a result."
            );
        }

        if (result.path("isError").asBoolean(false)) {
            throw new IllegalStateException(
                    "TeleX UCP reported an unsuccessful catalog request."
            );
        }

        JsonNode structuredContent = result.path("structuredContent");

        if (structuredContent.isObject()) {
            return structuredContent;
        }

        JsonNode content = result.path("content");

        if (content.isArray()) {
            for (JsonNode item : content) {

                if (!"text".equals(item.path("type").asText())) {
                    continue;
                }

                String text = item.path("text").asText();

                if (text == null || text.isBlank()) {
                    continue;
                }

                try {
                    return objectMapper.readTree(text);
                } catch (IOException exception) {
                    throw new IllegalStateException(
                            "Unable to parse TeleX catalog JSON response.",
                            exception
                    );
                }
            }
        }

        throw new IllegalStateException(
                "TeleX UCP response does not contain catalog data."
        );
    }
}
