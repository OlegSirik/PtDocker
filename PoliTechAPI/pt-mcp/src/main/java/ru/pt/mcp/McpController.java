package ru.pt.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Streamable HTTP MCP. Транспорт без доменной логики.
 * URL: /api/v1/{tenantCode}/mcp
 */
@RestController
@RequestMapping("/api/v1/{tenantCode}/mcp")
public class McpController {

    public static final String SESSION_HEADER = "Mcp-Session-Id";

    private final McpProtocolHandler handler;

    public McpController(McpProtocolHandler handler) {
        this.handler = handler;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<JsonNode> post(
            @PathVariable("tenantCode") String tenantCode,
            @RequestBody JsonNode body,
            HttpServletRequest request) {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        String accountId = request.getHeader("X-Account-Id");
        String sessionId = request.getHeader(SESSION_HEADER);
        if (sessionId == null || sessionId.isBlank()) {
            sessionId = handler.newSessionId();
        }
        JsonNode response = handler.handle(tenantCode, body, authorization, accountId);
        if (response == null) {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .header(SESSION_HEADER, sessionId)
                    .build();
        }
        return ResponseEntity.ok()
                .header(SESSION_HEADER, sessionId)
                .body(response);
    }
}
