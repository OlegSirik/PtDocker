package ru.pt.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class McpProtocolHandler {

    private final PlatformOperationsClient platform;
    private final ObjectMapper objectMapper;

    public McpProtocolHandler(PlatformOperationsClient platform, ObjectMapper objectMapper) {
        this.platform = platform;
        this.objectMapper = objectMapper;
    }

    public JsonNode handle(String tenantCode, JsonNode request, String authorization, String accountId) {
        if (request == null || request.isNull()) {
            return error(null, -32600, "Invalid Request");
        }
        String method = request.path("method").asText("");
        JsonNode id = request.get("id");
        boolean notification = id == null || id.isNull();
        try {
            ObjectNode result = switch (method) {
                case "initialize" -> initialize();
                case "notifications/initialized", "initialized" -> objectMapper.createObjectNode();
                case "tools/list" -> toolsList(tenantCode, authorization, accountId);
                case "tools/call" -> toolsCall(tenantCode, request.path("params"), authorization, accountId);
                case "resources/list" -> resourcesList(tenantCode, authorization, accountId);
                case "resources/read" -> resourcesRead(tenantCode, request.path("params"), authorization, accountId);
                case "prompts/list" -> promptsList();
                case "prompts/get" -> promptsGet(request.path("params"));
                case "ping" -> objectMapper.createObjectNode();
                default -> null;
            };
            if (notification) {
                return null;
            }
            if (result == null) {
                return error(id, -32601, "Method not found: " + method);
            }
            ObjectNode response = objectMapper.createObjectNode();
            response.put("jsonrpc", "2.0");
            response.set("id", id);
            response.set("result", result);
            return response;
        } catch (Exception ex) {
            if (notification) {
                return null;
            }
            return error(id, -32000, ex.getMessage());
        }
    }

    public String newSessionId() {
        return UUID.randomUUID().toString();
    }

    private ObjectNode initialize() {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", "2024-11-05");
        ObjectNode capabilities = result.putObject("capabilities");
        capabilities.putObject("tools");
        capabilities.putObject("resources");
        capabilities.putObject("prompts");
        ObjectNode serverInfo = result.putObject("serverInfo");
        serverInfo.put("name", "pt-mcp");
        serverInfo.put("version", "1.0.0");
        return result;
    }

    private ObjectNode toolsList(String tenantCode, String authorization, String accountId) {
        JsonNode catalog = platform.catalog(tenantCode, authorization, accountId);
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode tools = result.putArray("tools");
        JsonNode operations = catalog.path("operations");
        if (operations.isArray()) {
            for (JsonNode operation : operations) {
                ObjectNode tool = tools.addObject();
                String mcpName = operation.path("exposure").path("mcp").path("name").asText(
                        operation.path("operationId").asText());
                tool.put("name", mcpName);
                tool.put("description", operation.path("metadata").path("description").asText(""));
                JsonNode schema = operation.path("input").path("jsonSchema");
                tool.set("inputSchema", schema.isMissingNode()
                        ? objectMapper.createObjectNode().put("type", "object")
                        : schema);
            }
        }
        return result;
    }

    private ObjectNode toolsCall(String tenantCode, JsonNode params, String authorization, String accountId) {
        String name = params.path("name").asText();
        JsonNode arguments = params.path("arguments");
        JsonNode catalog = platform.catalog(tenantCode, authorization, accountId);
        String operationId = resolveOperationId(catalog, name);
        JsonNode executed = platform.execute(tenantCode, operationId, arguments, authorization, accountId);
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode content = result.putArray("content");
        ObjectNode text = content.addObject();
        text.put("type", "text");
        text.put("text", executed.toString());
        result.put("isError", executed.has("success") && !executed.path("success").asBoolean());
        return result;
    }

    private ObjectNode resourcesList(String tenantCode, String authorization, String accountId) {
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode resources = result.putArray("resources");
        JsonNode groups = platform.execute(
                tenantCode, "listProductGroups", objectMapper.createObjectNode(), authorization, accountId);
        JsonNode list = groups.path("result");
        if (list.isArray()) {
            for (JsonNode group : list) {
                ObjectNode resource = resources.addObject();
                String code = group.path("code").asText();
                resource.put("uri", "product-group://" + code + "/context");
                resource.put("name", group.path("name").asText(code));
                resource.put("mimeType", "application/json");
            }
        }
        return result;
    }

    private ObjectNode resourcesRead(String tenantCode, JsonNode params, String authorization, String accountId) {
        String uri = params.path("uri").asText("");
        String prefix = "product-group://";
        String suffix = "/context";
        if (!uri.startsWith(prefix) || !uri.endsWith(suffix)) {
            throw new IllegalArgumentException("Unknown resource: " + uri);
        }
        String groupCode = uri.substring(prefix.length(), uri.length() - suffix.length());
        ObjectNode input = objectMapper.createObjectNode();
        input.put("groupCode", groupCode);
        JsonNode executed = platform.execute(
                tenantCode, "getProductGroupContext", input, authorization, accountId);
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode contents = result.putArray("contents");
        ObjectNode item = contents.addObject();
        item.put("uri", uri);
        item.put("mimeType", "application/json");
        item.put("text", executed.toString());
        return result;
    }

    private ObjectNode promptsList() {
        ObjectNode result = objectMapper.createObjectNode();
        ArrayNode prompts = result.putArray("prompts");
        ObjectNode prompt = prompts.addObject();
        prompt.put("name", "create_product");
        prompt.put("description", "Создать страховой продукт по описанию пользователя");
        return result;
    }

    private ObjectNode promptsGet(JsonNode params) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", "Создать страховой продукт по описанию пользователя");
        ArrayNode messages = result.putArray("messages");
        ObjectNode message = messages.addObject();
        message.put("role", "user");
        ObjectNode content = message.putObject("content");
        content.put("type", "text");
        content.put("text", "Опиши объект страхования, ограничения и тариф. Линию бизнеса агент определит сам, проверит ограничения группы и запишет продуктовые ограничения в celRules на CEL.");
        return result;
    }

    private String resolveOperationId(JsonNode catalog, String mcpName) {
        JsonNode operations = catalog.path("operations");
        if (operations.isArray()) {
            for (JsonNode operation : operations) {
                String name = operation.path("exposure").path("mcp").path("name").asText();
                if (mcpName.equals(name) || mcpName.equals(operation.path("operationId").asText())) {
                    return operation.path("operationId").asText();
                }
            }
        }
        throw new IllegalArgumentException("Unknown MCP tool: " + mcpName);
    }

    private ObjectNode error(JsonNode id, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id == null || id.isNull()) {
            response.putNull("id");
        } else {
            response.set("id", id);
        }
        ObjectNode error = response.putObject("error");
        error.put("code", code);
        error.put("message", message == null ? "error" : message);
        return response;
    }
}
