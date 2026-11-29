package ru.pt.fronttest.bff;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.ResourceAccessException;
import ru.pt.fronttest.bff.dto.LoginRequest;
import ru.pt.fronttest.bff.dto.MessageResponse;
import ru.pt.fronttest.bff.dto.SessionView;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/bff")
public class BffController {

    private final PoliTechApiClient apiClient;
    private final ObjectMapper objectMapper;

    public BffController(PoliTechApiClient apiClient, ObjectMapper objectMapper) {
        this.apiClient = apiClient;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("politechApiUrl", apiClient.getBaseUrl());
        return body;
    }

    @GetMapping("/session")
    public ResponseEntity<?> session(HttpSession session) {
        String token = (String) session.getAttribute(BffSessionKeys.ACCESS_TOKEN);
        if (token == null || token.isBlank()) {
            return ResponseEntity.status(401).body(SessionView.anonymous());
        }
        return ResponseEntity.ok(SessionView.of(
                (String) session.getAttribute(BffSessionKeys.TENANT_CODE),
                (String) session.getAttribute(BffSessionKeys.USER_LOGIN),
                (String) session.getAttribute(BffSessionKeys.CLIENT_ID)));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        String tenantCode = trim(request.getTenantCode());
        String userLogin = trim(request.getUserLogin());
        String password = request.getPassword() == null ? "" : request.getPassword();
        String clientId = trim(request.getClientId());

        if (tenantCode.isEmpty() || userLogin.isEmpty() || password.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("tenantCode, userLogin and password are required"));
        }

        try {
            PoliTechApiClient.UpstreamResponse upstream =
                    apiClient.login(tenantCode, userLogin, password, clientId.isEmpty() ? null : clientId);

            JsonNode data = parseJson(upstream.body());
            String accessToken = textOrNull(data, "accessToken");
            if (!upstream.success() || accessToken == null || accessToken.isBlank()) {
                String message = textOrNull(data, "message");
                if (message == null) {
                    message = textOrNull(data, "error");
                }
                if (message == null || message.isBlank()) {
                    message = blankTo(upstream.body(), "Login failed");
                }
                return ResponseEntity.status(upstream.status() > 0 ? upstream.status() : 502)
                        .body(new MessageResponse(message));
            }

            HttpSession old = httpRequest.getSession(false);
            if (old != null) {
                old.invalidate();
            }
            HttpSession session = httpRequest.getSession(true);
            session.setAttribute(BffSessionKeys.ACCESS_TOKEN, accessToken);
            session.setAttribute(
                    BffSessionKeys.TOKEN_TYPE,
                    blankTo(textOrNull(data, "tokenType"), "Bearer"));
            session.setAttribute(BffSessionKeys.TENANT_CODE, tenantCode);
            session.setAttribute(BffSessionKeys.USER_LOGIN, userLogin);
            session.setAttribute(BffSessionKeys.CLIENT_ID, clientId.isEmpty() ? null : clientId);
            session.setAttribute(BffSessionKeys.ACCOUNT_ID, resolveAccountId(tenantCode, accessToken, tokenType(data)));

            return ResponseEntity.ok(SessionView.of(tenantCode, userLogin, clientId.isEmpty() ? null : clientId));
        } catch (ResourceAccessException ex) {
            return ResponseEntity.status(502).body(new MessageResponse(
                    "BFF cannot reach PoliTechAPI at " + apiClient.getBaseUrl() + ": " + ex.getMessage()));
        } catch (Exception ex) {
            return ResponseEntity.status(502).body(new MessageResponse("Login proxy error: " + ex.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/products")
    public ResponseEntity<String> products(@RequestParam(required = false) String insComp, HttpSession session) {
        String query = null;
        if (insComp != null && !insComp.isBlank()) {
            query = "insComp=" + URLEncoder.encode(insComp.trim(), StandardCharsets.UTF_8);
        }
        return forward(session, "GET", "admin/products", query, null);
    }

    @PostMapping(value = "/products", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> createProduct(@RequestBody JsonNode body, HttpSession session) {
        return forward(session, "POST", "admin/products", null, body);
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<String> deleteProduct(@PathVariable long id, HttpSession session) {
        return forward(session, "DELETE", "admin/products/" + id, null, null);
    }

    @GetMapping("/products/{id}/versions/{versionNo}")
    public ResponseEntity<String> productVersion(
            @PathVariable long id, @PathVariable long versionNo, HttpSession session) {
        return forward(session, "GET", "admin/products/" + id + "/versions/" + versionNo, null, null);
    }

    @PutMapping(value = "/products/{id}/versions/{versionNo}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> saveProductVersion(
            @PathVariable long id,
            @PathVariable long versionNo,
            @RequestBody JsonNode body,
            HttpSession session) {
        return forward(session, "PUT", "admin/products/" + id + "/versions/" + versionNo, null, body);
    }

    @DeleteMapping("/products/{id}/versions/{versionNo}")
    public ResponseEntity<String> deleteProductVersion(
            @PathVariable long id, @PathVariable long versionNo, HttpSession session) {
        return forward(session, "DELETE", "admin/products/" + id + "/versions/" + versionNo, null, null);
    }

    @PostMapping("/products/{id}/versions/{versionNo}/cmd/publish")
    public ResponseEntity<String> publishProduct(
            @PathVariable long id, @PathVariable long versionNo, HttpSession session) {
        return forward(session, "POST", "admin/products/" + id + "/versions/" + versionNo + "/cmd/publish", null, objectMapper.createObjectNode());
    }

    @PostMapping("/products/{id}/versions/{versionNo}/cmd/create")
    public ResponseEntity<String> createProductVersion(
            @PathVariable long id, @PathVariable long versionNo, HttpSession session) {
        return forward(session, "POST", "admin/products/" + id + "/versions/" + versionNo + "/cmd/create", null, objectMapper.createObjectNode());
    }

    @GetMapping("/ins-companies")
    public ResponseEntity<String> insCompanies(HttpSession session) {
        return forward(session, "GET", "admin/insCompanies", null, null);
    }

    @GetMapping("/lobs")
    public ResponseEntity<String> lobs(HttpSession session) {
        return forward(session, "GET", "admin/lobs", null, null);
    }

    @GetMapping("/policy-forms")
    public ResponseEntity<String> policyForms(HttpSession session) {
        return forward(session, "GET", "admin/policy-forms", null, null);
    }

    @PostMapping(value = "/quotes", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<String> quotes(@RequestBody JsonNode body, HttpSession session) {
        String token = (String) session.getAttribute(BffSessionKeys.ACCESS_TOKEN);
        String tenantCode = (String) session.getAttribute(BffSessionKeys.TENANT_CODE);
        String tokenType = (String) session.getAttribute(BffSessionKeys.TOKEN_TYPE);
        if (token == null || token.isBlank() || tenantCode == null || tenantCode.isBlank()) {
            return ResponseEntity.status(401)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"Not authenticated\"}");
        }
        if (body == null || body.isNull()) {
            return ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"JSON body required\"}");
        }

        try {
            String payload = objectMapper.writeValueAsString(body);
            PoliTechApiClient.UpstreamResponse upstream =
                    apiClient.quote(tenantCode, token, tokenType, payload);

            if (upstream.status() == 401 || upstream.status() == 403) {
                session.invalidate();
            }

            MediaType type = looksLikeJson(upstream.body()) ? MediaType.APPLICATION_JSON : MediaType.TEXT_PLAIN;
            return ResponseEntity.status(upstream.status())
                    .contentType(type)
                    .body(blankTo(upstream.body(), ""));
        } catch (ResourceAccessException ex) {
            return ResponseEntity.status(502)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"BFF cannot reach PoliTechAPI at "
                            + apiClient.getBaseUrl() + ": " + escapeJson(ex.getMessage()) + "\"}");
        } catch (Exception ex) {
            return ResponseEntity.status(502)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"Quote proxy error: " + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private String resolveAccountId(String tenantCode, String accessToken, String tokenType) {
        try {
            PoliTechApiClient.UpstreamResponse me =
                    apiClient.authorized("GET", tenantCode, accessToken, tokenType, null, "auth/me", null, null);
            JsonNode node = parseJson(me.body());
            if (!me.success() || node == null || node.isNull() || !node.has("accountId") || node.get("accountId").isNull()) {
                return null;
            }
            return node.get("accountId").asText();
        } catch (Exception ex) {
            return null;
        }
    }

    private static String tokenType(JsonNode data) {
        return blankTo(textOrNull(data, "tokenType"), "Bearer");
    }

    private ResponseEntity<String> forward(
            HttpSession session, String method, String pathAfterTenant, String rawQuery, JsonNode body) {
        String token = session == null ? null : (String) session.getAttribute(BffSessionKeys.ACCESS_TOKEN);
        String tenantCode = session == null ? null : (String) session.getAttribute(BffSessionKeys.TENANT_CODE);
        if (token == null || token.isBlank() || tenantCode == null || tenantCode.isBlank()) {
            return ResponseEntity.status(401)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"Not authenticated\"}");
        }
        String tokenType = (String) session.getAttribute(BffSessionKeys.TOKEN_TYPE);
        String accountId = (String) session.getAttribute(BffSessionKeys.ACCOUNT_ID);
        try {
            String payload = body == null || body.isNull() ? null : objectMapper.writeValueAsString(body);
            PoliTechApiClient.UpstreamResponse upstream = apiClient.authorized(
                    method, tenantCode, token, tokenType, accountId, pathAfterTenant, rawQuery, payload);
            if (upstream.status() == 401) {
                session.invalidate();
            }
            MediaType type = looksLikeJson(upstream.body()) ? MediaType.APPLICATION_JSON : MediaType.TEXT_PLAIN;
            return ResponseEntity.status(upstream.status() > 0 ? upstream.status() : 502)
                    .contentType(type)
                    .body(blankTo(upstream.body(), ""));
        } catch (ResourceAccessException ex) {
            return ResponseEntity.status(502)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"BFF cannot reach PoliTechAPI at "
                            + apiClient.getBaseUrl() + ": " + escapeJson(ex.getMessage()) + "\"}");
        } catch (Exception ex) {
            return ResponseEntity.status(502)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"Proxy error: " + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private JsonNode parseJson(String body) {
        if (body == null || body.isBlank()) {
            return objectMapper.nullNode();
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            return objectMapper.nullNode();
        }
    }

    private static String textOrNull(JsonNode node, String field) {
        if (node == null || node.isNull() || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        return node.get(field).asText();
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static boolean looksLikeJson(String body) {
        if (body == null) {
            return false;
        }
        String t = body.trim();
        return t.startsWith("{") || t.startsWith("[");
    }

    private static String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
