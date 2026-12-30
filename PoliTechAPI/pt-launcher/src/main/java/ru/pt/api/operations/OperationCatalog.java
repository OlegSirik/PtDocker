package ru.pt.api.operations;

import ru.pt.api.service.auth.AuthZ;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class OperationCatalog {

    record Spec(
            String operationId,
            String mcpName,
            String title,
            String description,
            AuthZ.ResourceType resourceType,
            AuthZ.Action action,
            Map<String, Object> inputSchema,
            Map<String, Object> outputSchema
    ) {
    }

    private static final List<Spec> SPECS = List.of(
            spec("getOperationCatalog", "get_operation_catalog",
                    "Каталог операций",
                    "Возвращает операции, доступные текущему пользователю.",
                    null, null,
                    objectSchema(Map.of(), List.of())),
            spec("listProductGroups", "list_product_groups",
                    "Список групп продуктов",
                    "Возвращает активные LOB тенанта: код, имя, описание, семантику, объект страхования и покрытия.",
                    AuthZ.ResourceType.LOB, AuthZ.Action.LIST,
                    objectSchema(Map.of(), List.of())),
            spec("searchProductGroups", "search_product_groups",
                    "Поиск групп продуктов",
                    "Ищет подходящие LOB по запросу пользователя: название, описание, синонимы, примеры и отрицательные примеры. Возвращает results с groupCode и matchedBy.",
                    AuthZ.ResourceType.LOB, AuthZ.Action.LIST,
                    objectSchema(Map.of(
                            "query", Map.of("type", "string", "description", "Описание страхуемого объекта, вида страхования или назначения продукта"),
                            "limit", Map.of("type", "integer", "description", "Максимум результатов, по умолчанию 5")
                    ), List.of("query"))),
            spec("searchSimilarProducts", "search_similar_products",
                    "Поиск похожих опубликованных продуктов",
                    "Ищет похожие PROD-продукты в выбранной LOB по семантическому описанию. Используй результаты как ориентир по структуре и бизнес-модели; не изменяй найденный продукт.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.LIST,
                    objectSchema(Map.of(
                            "lob", Map.of("type", "string", "description", "Код выбранной LOB"),
                            "query", Map.of("type", "string", "description", "Словесное описание нового продукта, объекта страхования, рисков, покрытий и отличий"),
                            "limit", Map.of("type", "integer", "description", "Максимум результатов, по умолчанию 10, не более 50")
                    ), List.of("lob", "query"))),
            spec("getProductGroupContext", "get_product_group_context",
                    "Контекст группы продуктов",
                    "Полный контекст LOB: описание, семантика, переменные с именами/примерами, покрытия, файлы, коэффициенты, шаблоны калькулятора с llmText, правила и справочники varList.",
                    AuthZ.ResourceType.LOB, AuthZ.Action.VIEW,
                    objectSchema(Map.of(
                            "groupCode", Map.of("type", "string", "description", "Код LOB из searchProductGroups или listProductGroups")
                    ), List.of("groupCode"))),
            spec("createProductDraft", "create_product_draft",
                    "Создать черновик продукта",
                    "Создаёт продукт в статусе DEV. Копирует переменные и файлы LOB.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.MANAGE,
                    objectSchema(Map.of(
                            "lob", Map.of("type", "string"),
                            "code", Map.of("type", "string"),
                            "name", Map.of("type", "string"),
                            "insCompanyId", Map.of("type", "integer")
                    ), List.of("lob", "code", "name"))),
            spec("getProductContext", "get_product_context",
                    "Контекст продукта",
                    "Возвращает DEV-версию продукта, пакеты, валидаторы и калькулятор.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.VIEW,
                    objectSchema(Map.of(
                            "productId", Map.of("type", "integer"),
                            "versionNo", Map.of("type", "integer")
                    ), List.of("productId"))),
            spec("applyProductChanges", "apply_product_changes",
                    "Применить бизнес-изменения продукта",
                    "Адресные команды: setVar, addCelRule, addCover, setTariffTable, setRating. Продуктовые ограничения записывай командой addCelRule. JSON Patch не используется. Коды бери из контекста LOB.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.MANAGE,
                    applyProductChangesSchema()),
            spec("validateProduct", "validate_product",
                    "Проверить продукт",
                    "Проверяет готовность DEV-продукта к тестовой котировке.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.VIEW,
                    objectSchema(Map.of(
                            "productId", Map.of("type", "integer"),
                            "versionNo", Map.of("type", "integer")
                    ), List.of("productId"))),
            spec("calculateTestQuote", "calculate_test_quote",
                    "Тестовая котировка",
                    "Считает премию по DEV-версии. Основной вход: policy или карта vars по varCode из LOB. Поля devicePrice, tradeMark, deviceTypeCode и age оставлены только для совместимости.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.QUOTE,
                    calculateTestQuoteSchema()),
            spec("publishProductVersion", "publish_product_version",
                    "Опубликовать версию продукта",
                    "Публикует DEV-версию в PROD. Вызывай только если пользователь явно попросил публикацию.",
                    AuthZ.ResourceType.PRODUCT, AuthZ.Action.GO2PROD,
                    objectSchema(Map.of(
                            "productId", Map.of("type", "integer"),
                            "versionNo", Map.of("type", "integer")
                    ), List.of("productId", "versionNo")))
    );

    private OperationCatalog() {
    }

    static List<Spec> specs() {
        return SPECS;
    }

    static Spec require(String operationId) {
        return SPECS.stream()
                .filter(spec -> spec.operationId().equals(operationId))
                .findFirst()
                .orElse(null);
    }

    static Spec byMcpName(String mcpName) {
        return SPECS.stream()
                .filter(spec -> spec.mcpName().equals(mcpName))
                .findFirst()
                .orElse(null);
    }

    static Map<String, Object> definition(Spec spec) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("title", spec.title());
        metadata.put("description", spec.description());

        Map<String, Object> mcp = new LinkedHashMap<>();
        mcp.put("name", spec.mcpName());
        mcp.put("description", spec.description());
        Map<String, Object> exposure = new LinkedHashMap<>();
        exposure.put("mcp", mcp);
        exposure.put("http", true);

        Map<String, Object> input = new LinkedHashMap<>();
        input.put("jsonSchema", spec.inputSchema());

        Map<String, Object> output = new LinkedHashMap<>();
        output.put("jsonSchema", spec.outputSchema());

        Map<String, Object> authorization = new LinkedHashMap<>();
        if (spec.resourceType() != null) {
            authorization.put("resource", spec.resourceType().name());
            authorization.put("action", spec.action().name());
        } else {
            authorization.put("authenticated", true);
        }

        Map<String, Object> execution = new LinkedHashMap<>();
        execution.put("http", "POST /api/v1/{tenantCode}/admin/operations/" + spec.operationId());

        Map<String, Object> audit = new LinkedHashMap<>();
        audit.put("enabled", true);

        Map<String, Object> definition = new LinkedHashMap<>();
        definition.put("operationId", spec.operationId());
        definition.put("version", 1);
        definition.put("domain", "product");
        definition.put("metadata", metadata);
        definition.put("exposure", exposure);
        definition.put("input", input);
        definition.put("output", output);
        definition.put("authorization", authorization);
        definition.put("execution", execution);
        definition.put("audit", audit);
        return definition;
    }

    static List<Map<String, Object>> catalogEntries(List<Spec> allowed) {
        List<Map<String, Object>> entries = new ArrayList<>();
        for (Spec spec : allowed) {
            entries.add(definition(spec));
        }
        return entries;
    }

    private static Spec spec(
            String operationId,
            String mcpName,
            String title,
            String description,
            AuthZ.ResourceType resourceType,
            AuthZ.Action action,
            Map<String, Object> inputSchema) {
        return new Spec(operationId, mcpName, title, description, resourceType, action,
                inputSchema, outputSchema(operationId));
    }

    private static Map<String, Object> applyProductChangesSchema() {
        Map<String, Object> commands = new LinkedHashMap<>();
        commands.put("type", "array");
        commands.put("items", Map.of("oneOf", List.of(
                commandSchema("setVar", Map.of(
                        "varCode", Map.of("type", "string", "description", "Код переменной из vars LOB"),
                        "isDeleted", Map.of("type", "boolean"),
                        "isTarifFactor", Map.of("type", "boolean"),
                        "isOptional", Map.of("type", "boolean"),
                        "varValue", Map.of("type", "string"),
                        "varList", Map.of("type", "string")
                ), List.of("type", "varCode")),
                commandSchema("addQuoteValidator", Map.of(
                        "keyLeft", Map.of("type", "string", "description", "Код переменной продукта"),
                        "ruleType", Map.of("type", "string", "enum", List.of("NOT_NULL", "EQUAL", "NOT_EQUAL", "GREATER", "LESS", "GREATER_OR_EQUAL", "LESS_OR_EQUAL", "IN")),
                        "valueRight", Map.of("type", "string", "description", "Сравниваемое значение; не используй CONST"),
                        "errorText", Map.of("type", "string"),
                        "dataType", Map.of("type", "string")
                ), List.of("type", "keyLeft", "ruleType")),
                commandSchema("addCelRule", celRuleCommandProperties(),
                        List.of("type", "code", "name", "expression", "message", "llmText")),
                commandSchema("addCover", Map.of(
                        "packageCode", Map.of("type", "string"),
                        "coverCode", Map.of("type", "string", "description", "coverCode из covers LOB"),
                        "isMandatory", Map.of("type", "boolean"),
                        "sumInsuredMode", Map.of("type", "string"),
                        "premiumMode", Map.of("type", "string")
                ), List.of("type", "coverCode")),
                commandSchema("setTariffTable", Map.of(
                        "packageCode", Map.of("type", "string"),
                        "varCode", Map.of("type", "string", "description", "Код тарифной таблицы, например Table_DiscretTariff"),
                        "varName", Map.of("type", "string"),
                        "altVarCode", Map.of("type", "string"),
                        "altVarValue", Map.of("type", "number"),
                        "errorTextIfNotFound", Map.of("type", "string"),
                        "resultAggregate", Map.of("type", "string", "enum", List.of("SUM", "MAX", "MIN", "AVG"), "description", "Агрегация. Обязательна при колонке ARRAY_STRING: SUM, MAX, MIN или AVG. Иначе поиск берёт одну строку"),
                        "columns", Map.of(
                                "type", "array",
                                "minItems", 1,
                                "maxItems", 10,
                                "items", objectSchema(Map.of(
                                        "varCode", Map.of("type", "string", "description", "Код тарифного фактора из vars продукта"),
                                        "varDataType", Map.of("type", "string"),
                                        "nr", Map.of("type", "integer"),
                                        "conditionOperator", Map.of("type", "string", "enum", List.of("=", ">", "<", ">=", "<=", "<>", "LIKE", "IN")),
                                        "sortOrder", Map.of("type", "string")
                                ), List.of("varCode", "conditionOperator"))
                        ),
                        "rows", Map.of(
                                "type", "array",
                                "items", objectSchema(Map.of(
                                        "conditionValue", Map.of("type", "array", "items", Map.of("type", List.of("string", "null"))),
                                        "resultValue", Map.of("type", "number")
                                ), List.of("conditionValue", "resultValue"))
                        )
                ), List.of("type", "varCode", "columns", "rows")),
                commandSchema("setRating", Map.of(
                        "packageCode", Map.of("type", "string"),
                        "constants", Map.of(
                                "type", "array",
                                "description", "Константы CONST калькулятора. Пороги и тарифы не пиши числом в формуле.",
                                "items", objectSchema(Map.of(
                                        "varCode", Map.of("type", "string"),
                                        "varName", Map.of("type", "string"),
                                        "varValue", Map.of("type", "string")
                                ), List.of("varCode", "varValue"))
                        ),
                        "lines", Map.of(
                                "type", "array",
                                "items", objectSchema(Map.of(
                                        "nr", Map.of("type", "integer"),
                                        "conditionLeft", Map.of("type", "string"),
                                        "conditionOperator", Map.of("type", "string"),
                                        "conditionRight", Map.of("type", "string", "description", "Код CONST, не числовой порог"),
                                        "expressionResult", Map.of("type", "string"),
                                        "expressionLeft", Map.of("type", "string"),
                                        "expressionOperator", Map.of("type", "string"),
                                        "expressionRight", Map.of("type", "string"),
                                        "postProcessor", Map.of("type", "string")
                                ), List.of("expressionResult", "expressionLeft"))
                        )
                ), List.of("type", "lines"))
        )));
        return objectSchema(Map.of(
                "productId", Map.of("type", "integer"),
                "versionNo", Map.of("type", "integer"),
                "commands", commands
        ), List.of("productId", "commands"));
    }

    private static Map<String, Object> calculateTestQuoteSchema() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("productId", Map.of("type", "integer"));
        properties.put("versionNo", Map.of("type", "integer"));
        properties.put("packageCode", Map.of("type", "string"));
        properties.put("policy", Map.of("type", "object", "description", "Полный JSON договора"));
        properties.put("vars", Map.of(
                "type", "object",
                "additionalProperties", true,
                "description", "Карта varCode -> значение из контекста продукта/LOB"));
        properties.put("devicePrice", Map.of("type", "number", "description", "Совместимость: цена устройства, если такая переменная есть в продукте"));
        properties.put("tradeMark", Map.of("type", "string", "description", "Совместимость: торговая марка устройства"));
        properties.put("deviceTypeCode", Map.of("type", "string", "description", "Совместимость: код типа устройства"));
        properties.put("age", Map.of("type", "integer", "description", "Совместимость: возраст страхователя, переводится в birthDate"));
        return objectSchema(properties, List.of("productId"));
    }

    private static Map<String, Object> celRuleCommandProperties() {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("code", Map.of("type", "string", "description", "Уникальный код правила, например DEVICE_PRICE_MAX_100000"));
        properties.put("name", Map.of("type", "string"));
        properties.put("scopeType", Map.of("type", "string", "description", "Всегда PRODUCT"));
        properties.put("scopeCode", Map.of("type", "string", "description", "Код продукта"));
        properties.put("ruleType", Map.of("type", "string", "description", "Для ограничений котировки: PRE_QUOTE_VALIDATION"));
        properties.put("priority", Map.of("type", "integer"));
        properties.put("recordStatus", Map.of("type", "string"));
        properties.put("expressionLanguage", Map.of("type", "string", "description", "Всегда CEL"));
        properties.put("expression", Map.of("type", "string", "description", "Код ограничения на CEL"));
        properties.put("message", Map.of("type", "string", "description", "Текст ошибки для пользователя"));
        properties.put("llmText", Map.of("type", "string", "description", "Описание правила на естественном языке"));
        return properties;
    }

    private static Map<String, Object> commandSchema(String type, Map<String, Object> extraProperties, List<String> required) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("type", Map.of("type", "string", "const", type));
        properties.putAll(extraProperties);
        return objectSchema(properties, required);
    }

    private static Map<String, Object> outputSchema(String operationId) {
        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();

        switch (operationId) {
            case "getOperationCatalog" -> {
                properties.put("operations", arrayOf(Map.of("type", "object")));
                required.add("operations");
            }
            case "listProductGroups" -> {
                return arrayOf(Map.of("type", "object"));
            }
            case "searchSimilarProducts" -> {
                return arrayOf(Map.of("type", "object"));
            }
            case "searchProductGroups" -> {
                properties.put("query", Map.of("type", "string"));
                properties.put("results", arrayOf(Map.of("type", "object")));
            }
            case "getProductGroupContext", "getProductContext" -> {
                properties.put("id", Map.of("type", "integer"));
                properties.put("code", Map.of("type", "string"));
                properties.put("name", Map.of("type", "string"));
                properties.put("description", Map.of("type", "string"));
                properties.put("semantic", Map.of("type", List.of("object", "null")));
                properties.put("phType", Map.of("type", List.of("string", "null")));
                properties.put("insObjectType", Map.of("type", List.of("string", "null")));
                properties.put("covers", arrayOf(Map.of("type", "object")));
                properties.put("files", arrayOf(Map.of("type", "object")));
                properties.put("coefficients", arrayOf(Map.of("type", "object")));
                properties.put("vars", arrayOf(Map.of("type", "object")));
                properties.put("calculatorTemplates", arrayOf(Map.of("type", "object")));
                properties.put("rules", arrayOf(Map.of("type", "object")));
                properties.put("constraints", arrayOf(Map.of("type", "object")));
                properties.put("product", Map.of("type", "object"));
                properties.put("calculator", Map.of("type", List.of("object", "null")));
                properties.put("coefficientTables", Map.of("type", "object"));
                properties.put("celRules", arrayOf(Map.of("type", "object")));
            }
            case "createProductDraft" -> {
                properties.put("productId", Map.of("type", "integer"));
                properties.put("versionNo", Map.of("type", "integer"));
                properties.put("versionStatus", Map.of("type", "string"));
                properties.put("code", Map.of("type", "string"));
                properties.put("name", Map.of("type", "string"));
                properties.put("lob", Map.of("type", "string"));
                properties.put("lockVersion", Map.of("type", List.of("integer", "null")));
                required.addAll(List.of("productId", "versionNo", "versionStatus", "code", "name", "lob"));
            }
            case "applyProductChanges" -> {
                properties.put("product", Map.of("type", "object"));
                properties.put("calculator", Map.of("type", List.of("object", "null")));
                properties.put("coefficientTables", Map.of("type", "object"));
                properties.put("celRules", arrayOf(Map.of("type", "object")));
            }
            case "validateProduct" -> {
                properties.put("ok", Map.of("type", "boolean"));
                properties.put("issues", arrayOf(Map.of("type", "string")));
                required.addAll(List.of("ok", "issues"));
            }
            case "calculateTestQuote" -> {
                properties.put("premium", Map.of("type", "number"));
                properties.put("result", Map.of("type", "object"));
            }
            case "publishProductVersion" -> {
                properties.put("productId", Map.of("type", "integer"));
                properties.put("versionNo", Map.of("type", "integer"));
                properties.put("versionStatus", Map.of("type", "string"));
                required.addAll(List.of("productId", "versionNo", "versionStatus"));
            }
            default -> {
                properties.put("result", Map.of("type", "object"));
            }
        }
        return objectSchema(properties, required);
    }

    private static Map<String, Object> arrayOf(Map<String, Object> itemSchema) {
        return Map.of("type", "array", "items", itemSchema);
    }

    private static Map<String, Object> objectSchema(Map<String, Object> properties, List<String> required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("properties", properties);
        if (required != null && !required.isEmpty()) {
            schema.put("required", required);
        }
        return schema;
    }
}
