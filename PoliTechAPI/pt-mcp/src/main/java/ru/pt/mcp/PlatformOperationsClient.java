package ru.pt.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * HTTP-клиент платформенного Operations API. Доменные сервисы не вызываются.
 */
@Component
public class PlatformOperationsClient {

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public PlatformOperationsClient(
            ObjectMapper objectMapper,
            @Value("${pt.mcp.platform-base-url:http://127.0.0.1:8080}") String baseUrl) {
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public JsonNode catalog(String tenantCode, String authorization, String accountId) {
        return get("/api/v1/" + tenantCode + "/admin/operations", authorization, accountId);
    }

    public JsonNode definition(String tenantCode, String operationId, String authorization, String accountId) {
        return get("/api/v1/" + tenantCode + "/admin/operations/" + operationId, authorization, accountId);
    }

    public JsonNode execute(String tenantCode, String operationId, JsonNode input, String authorization, String accountId) {
        RestClient.RequestBodySpec spec = restClient.post()
                .uri("/api/v1/" + tenantCode + "/admin/operations/" + operationId)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);
        applyAuth(spec, authorization, accountId);
        String body = spec.body(input == null ? objectMapper.createObjectNode() : input)
                .retrieve()
                .body(String.class);
        return read(body);
    }

    private JsonNode get(String path, String authorization, String accountId) {
        RestClient.RequestHeadersSpec<?> spec = restClient.get()
                .uri(path)
                .accept(MediaType.APPLICATION_JSON);
        applyAuth(spec, authorization, accountId);
        String body = spec.retrieve().body(String.class);
        return read(body);
    }

    private static void applyAuth(RestClient.RequestHeadersSpec<?> spec, String authorization, String accountId) {
        if (authorization != null && !authorization.isBlank()) {
            spec.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        if (accountId != null && !accountId.isBlank()) {
            spec.header("X-Account-Id", accountId);
        }
    }

    private JsonNode read(String body) {
        try {
            if (body == null || body.isBlank()) {
                return objectMapper.createObjectNode();
            }
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            throw new IllegalStateException("Platform Operations API returned invalid JSON", ex);
        }
    }
}
