package ru.pt.product.llm.prompt;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.calculator.CalculatorVar;
import ru.pt.api.dto.calculator.CoefficientColumn;
import ru.pt.api.dto.calculator.CoefficientDef;
import ru.pt.api.dto.calculator.FormulaDef;
import ru.pt.api.dto.calculator.FormulaLine;
import ru.pt.api.dto.llm.LlmTaskType;
import ru.pt.api.dto.product.LobCover;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.ProductBundle;
import ru.pt.api.dto.product.ProductBundleCalculator;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvCover;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.ValidatorRule;
import ru.pt.api.dto.rules.RuleDto;
import ru.pt.product.llm.provider.LlmMessage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PromptAssembler {

    private static final Map<LlmTaskType, String> PROMPT_CACHE = new ConcurrentHashMap<>();

    private final VarsContextFormatter varsContextFormatter;
    private final ObjectMapper objectMapper;

    public PromptAssembler(VarsContextFormatter varsContextFormatter, ObjectMapper objectMapper) {
        this.varsContextFormatter = varsContextFormatter;
        this.objectMapper = objectMapper;
    }

    public List<LlmMessage> assemble(
            LlmTaskType taskType,
            String userMessage,
            ProductVersionModel product,
            Long tenantId) {
        String system = loadPrompt(taskType);
        String varsText = taskType == LlmTaskType.RULE
                ? varsContextFormatter.formatForRules(product.getVars(), tenantId)
                : varsContextFormatter.format(product.getVars(), tenantId);
        String celRulesHint = taskType == LlmTaskType.RULE
                ? """

                Правила CEL для condition:
                - проверка null: только голый varCode (ph_doc_typeCode != null), НЕ str("varCode") != null
                - NUMBER для сравнений: num("varCode"); перед > < >= <= сначала varCode != null
                - STRING для in [...] и сравнения строк: str("varCode")
                - если у переменной указаны «допустимые значения», используй только коды из списка;
                  при отсутствии подходящего кода верни {"error": true, "message": "..."}, не придумывай новые коды
                """
                : "";
        String user = """
                Запрос пользователя:
                %s

                Продукт: %s (%s), версия %s
                %s
                Словарь переменных (varCode: описание [тип, в CEL: ...]):
                %s
                """.formatted(
                userMessage,
                nullToEmpty(product.getCode()),
                nullToEmpty(product.getLob()),
                product.getVersionNo() != null ? product.getVersionNo() : "",
                celRulesHint,
                varsText);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    public List<LlmMessage> assembleForLob(
            LlmTaskType taskType,
            String userMessage,
            String lobCode,
            String lobName,
            List<PvVar> vars,
            Long tenantId) {
        String system = loadPrompt(taskType);
        String varsText = taskType == LlmTaskType.RULE
                ? varsContextFormatter.formatForRules(vars, tenantId)
                : varsContextFormatter.format(vars, tenantId);
        String celRulesHint = taskType == LlmTaskType.RULE
                ? """

                Правила CEL для condition:
                - проверка null: только голый varCode (ph_doc_typeCode != null), НЕ str("varCode") != null
                - NUMBER для сравнений: num("varCode"); перед > < >= <= сначала varCode != null
                - STRING для in [...] и сравнения строк: str("varCode")
                - если у переменной указаны «допустимые значения», используй только коды из списка;
                  при отсутствии подходящего кода верни {"error": true, "message": "..."}, не придумывай новые коды
                """
                : "";
        String user = """
                Запрос пользователя:
                %s

                LOB: %s (%s)
                %s
                Словарь переменных (varCode: описание [тип, в CEL: ...]):
                %s
                """.formatted(
                userMessage,
                nullToEmpty(lobCode),
                nullToEmpty(lobName),
                celRulesHint,
                varsText);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    public List<LlmMessage> assembleForSchema(
            String userMessage,
            String contractCode,
            List<LobVar> schemaVars,
            String parentVarCodeHint,
            String existingRefdictsText) {
        String system = loadPrompt(LlmTaskType.SCHEMA);
        String schemaText = varsContextFormatter.formatSchema(schemaVars);
        String parentHint = (parentVarCodeHint != null && !parentVarCodeHint.isBlank())
                ? "\nПредпочтительный родитель (parentVarCode): " + parentVarCodeHint.trim() + "\n"
                : "";
        String user = """
                Запрос пользователя:
                %s

                Модель договора (contractCode): %s
                %s
                Существующие справочники тенанта (коды):
                %s

                Текущая схема (varCode | varName | varPath | varType | id | parent_id | varList):
                %s
                """.formatted(
                userMessage,
                nullToEmpty(contractCode),
                parentHint,
                existingRefdictsText == null || existingRefdictsText.isBlank()
                        ? "(нет)"
                        : existingRefdictsText,
                schemaText.isBlank() ? "(пусто)" : schemaText);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    public List<LlmMessage> assembleForRefdict(
            String userMessage,
            String existingRefdictsText,
            String selectedDictCode,
            String selectedDictItemsText) {
        String system = loadPrompt(LlmTaskType.REFDICT);
        String selectedHint = (selectedDictCode != null && !selectedDictCode.isBlank())
                ? """
                  Выбранный на странице справочник: %s
                  Текущие значения выбранного справочника (code | name):
                  %s
                  """.formatted(
                        selectedDictCode.trim(),
                        selectedDictItemsText == null || selectedDictItemsText.isBlank()
                                ? "(пусто)"
                                : selectedDictItemsText)
                : "Выбранный справочник: (нет)\n";
        String user = """
                Запрос пользователя:
                %s

                Существующие справочники тенанта (code | name):
                %s

                %s
                """.formatted(
                userMessage,
                existingRefdictsText == null || existingRefdictsText.isBlank()
                        ? "(нет)"
                        : existingRefdictsText,
                selectedHint);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    public List<LlmMessage> assembleCalculator(String userMessage, CalculatorModel currentCalculator) {
        String system = loadPrompt(LlmTaskType.CALCULATOR);
        String calculatorJson = serializeCalculatorContext(currentCalculator);
        String user = """
                Запрос пользователя:
                %s

                currentCalculator:
                %s
                """.formatted(userMessage, calculatorJson);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    public List<LlmMessage> assembleForPackages(
            String userMessage,
            ProductVersionModel product,
            LobModel lob) {
        String system = loadPrompt(LlmTaskType.PACKAGE);
        String existingPackages = formatExistingPackages(product != null ? product.getPackages() : null);
        String lobCovers = formatLobCovers(lob != null ? lob.getMpCovers() : null);
        String user = """
                Запрос пользователя:
                %s

                Продукт: %s (%s), версия %s

                Существующие пакеты:
                %s

                Каталог покрытий LOB (используй только эти code для covers):
                %s
                """.formatted(
                userMessage,
                nullToEmpty(product != null ? product.getCode() : null),
                nullToEmpty(product != null ? product.getLob() : null),
                product != null && product.getVersionNo() != null ? product.getVersionNo() : "",
                existingPackages,
                lobCovers);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    private String formatExistingPackages(List<PvPackage> packages) {
        if (packages == null || packages.isEmpty()) {
            return "(пусто)";
        }
        StringBuilder sb = new StringBuilder();
        for (PvPackage pkg : packages) {
            if (pkg == null) {
                continue;
            }
            sb.append("- ").append(nullToEmpty(pkg.getCode()))
                    .append(" | ").append(nullToEmpty(pkg.getName()))
                    .append(" | covers: ");
            List<PvCover> covers = pkg.getCovers();
            if (covers == null || covers.isEmpty()) {
                sb.append("(нет)");
            } else {
                List<String> codes = new ArrayList<>();
                for (PvCover cover : covers) {
                    if (cover != null && cover.getCode() != null && !cover.getCode().isBlank()) {
                        codes.add(cover.getCode());
                    }
                }
                sb.append(codes.isEmpty() ? "(нет)" : String.join(", ", codes));
            }
            sb.append('\n');
        }
        return sb.toString().trim();
    }

    private String formatLobCovers(List<LobCover> covers) {
        if (covers == null || covers.isEmpty()) {
            return "(пусто — можно предложить code, но лучше уточнить у пользователя)";
        }
        StringBuilder sb = new StringBuilder();
        for (LobCover cover : covers) {
            if (cover == null || cover.getCoverCode() == null || cover.getCoverCode().isBlank()) {
                continue;
            }
            sb.append("- ").append(cover.getCoverCode().trim())
                    .append(" | ").append(nullToEmpty(cover.getCoverName()))
                    .append('\n');
        }
        String text = sb.toString().trim();
        return text.isBlank() ? "(пусто)" : text;
    }

    private String serializeCalculatorContext(CalculatorModel calculator) {
        if (calculator == null) {
            return "{}";
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", calculator.getId());
            payload.put("productId", calculator.getProductId());
            payload.put("productCode", calculator.getProductCode());
            payload.put("versionNo", calculator.getVersionNo());
            payload.put("packageNo", calculator.getPackageNo());
            payload.put("llmText", calculator.getLlmText());
            payload.put("vars", slimVars(calculator.getVars()));
            payload.put("formulas", calculator.getFormulas() != null ? calculator.getFormulas() : List.of());
            payload.put("coefficients", calculator.getCoefficients() != null ? calculator.getCoefficients() : List.of());
            // Compact JSON: pretty-print inflates prompt tokens and slows the model.
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize currentCalculator for LLM", ex);
        }
    }

    private List<Map<String, String>> slimVars(List<CalculatorVar> vars) {
        if (vars == null || vars.isEmpty()) {
            return List.of();
        }
        List<Map<String, String>> result = new ArrayList<>();
        for (CalculatorVar var : vars) {
            if (var == null || var.getVarCode() == null || var.getVarCode().isBlank()) {
                continue;
            }
            Map<String, String> item = new LinkedHashMap<>();
            item.put("varCode", var.getVarCode());
            item.put("varName", firstNonBlank(var.getVarName(), var.getVarCode()));
            if (var.getVarKind() != null) {
                item.put("varKind", var.getVarKind().name());
            }
            result.add(item);
        }
        return result;
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    public List<LlmMessage> assemblePublishReview(ProductBundle bundle) {
        String system = loadPrompt(LlmTaskType.PUBLISH_REVIEW);
        String payload = serializePublishReview(bundle);
        String user = """
                Проверь настройку продукта перед выводом в прод.

                %s
                """.formatted(payload);
        return List.of(
                new LlmMessage("system", system),
                new LlmMessage("user", user));
    }

    private String serializePublishReview(ProductBundle bundle) {
        ProductVersionModel product = bundle != null ? bundle.getProduct() : null;
        Set<String> productVarCodes = productVarCodes(product);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("product", slimProduct(product));
        payload.put("allowedVarCodes", new ArrayList<>(productVarCodes));
        payload.put("calculators", slimCalculators(bundle, productVarCodes));
        payload.put("celRules", slimCelRules(bundle != null ? bundle.getCelRules() : null));
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize product for publish review", ex);
        }
    }

    private Map<String, Object> slimProduct(ProductVersionModel product) {
        Map<String, Object> item = new LinkedHashMap<>();
        if (product == null) {
            return item;
        }
        item.put("code", product.getCode());
        item.put("name", product.getName());
        item.put("lob", product.getLob());
        item.put("vars", slimProductVars(product.getVars()));
        item.put("packages", slimPackages(product.getPackages()));
        item.put("quoteValidator", slimValidators(product.getQuoteValidator()));
        item.put("saveValidator", slimValidators(product.getSaveValidator()));
        return item;
    }

    private List<Map<String, Object>> slimProductVars(List<PvVar> vars) {
        if (vars == null || vars.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (PvVar var : vars) {
            if (var == null || var.getVarCode() == null || var.getVarCode().isBlank()) {
                continue;
            }
            if ("TEXT".equalsIgnoreCase(var.getVarType())) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("varCode", var.getVarCode());
            item.put("varName", firstNonBlank(var.getVarName(), var.getVarCode()));
            if (var.getVarDataType() != null) {
                item.put("varDataType", var.getVarDataType().name());
            }
            item.put("varPath", nullToEmpty(var.getVarPath()));
            item.put("isDeleted", var.getIsDeleted());
            result.add(item);
        }
        return result;
    }

    private Set<String> productVarCodes(ProductVersionModel product) {
        Set<String> codes = new LinkedHashSet<>();
        if (product == null || product.getVars() == null) {
            return codes;
        }
        for (PvVar var : product.getVars()) {
            if (var == null || var.getVarCode() == null || var.getVarCode().isBlank() || var.getIsDeleted()) {
                continue;
            }
            codes.add(var.getVarCode());
        }
        return codes;
    }

    private List<Map<String, Object>> slimPackages(List<PvPackage> packages) {
        if (packages == null || packages.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (PvPackage pkg : packages) {
            if (pkg == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", pkg.getCode());
            item.put("name", pkg.getName());
            List<Map<String, Object>> covers = new ArrayList<>();
            if (pkg.getCovers() != null) {
                for (PvCover cover : pkg.getCovers()) {
                    if (cover == null || cover.getCode() == null || cover.getCode().isBlank()) {
                        continue;
                    }
                    Map<String, Object> coverItem = new LinkedHashMap<>();
                    coverItem.put("code", cover.getCode());
                    coverItem.put("isMandatory", Boolean.TRUE.equals(cover.getIsMandatory()));
                    covers.add(coverItem);
                }
            }
            item.put("covers", covers);
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> slimValidators(List<ValidatorRule> rules) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (ValidatorRule rule : rules) {
            if (rule == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("keyLeft", rule.getKeyLeft());
            item.put("keyRight", rule.getKeyRight());
            item.put("ruleType", rule.getRuleType());
            item.put("validatorType", rule.getValidatorType());
            item.put("valueRight", rule.getValueRight());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> slimCalculators(ProductBundle bundle, Set<String> productVarCodes) {
        if (bundle == null || bundle.getCalculators() == null) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProductBundleCalculator item : bundle.getCalculators()) {
            if (item == null || item.getCalculator() == null) {
                continue;
            }
            CalculatorModel calculator = item.getCalculator();
            Set<String> allowed = new LinkedHashSet<>(productVarCodes);
            if (calculator.getVars() != null) {
                for (CalculatorVar var : calculator.getVars()) {
                    if (var != null && var.getVarCode() != null && !var.getVarCode().isBlank()) {
                        allowed.add(var.getVarCode());
                    }
                }
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("packageNo", calculator.getPackageNo());
            payload.put("allowedVarCodes", new ArrayList<>(allowed));
            payload.put("vars", slimCalculatorVars(calculator.getVars()));
            payload.put("formulas", slimFormulas(calculator.getFormulas()));
            payload.put("coefficients", slimCoefficients(calculator.getCoefficients()));
            result.add(payload);
        }
        return result;
    }

    private List<Map<String, String>> slimCalculatorVars(List<CalculatorVar> vars) {
        if (vars == null || vars.isEmpty()) {
            return List.of();
        }
        List<Map<String, String>> result = new ArrayList<>();
        for (CalculatorVar var : vars) {
            if (var == null || var.getVarCode() == null || var.getVarCode().isBlank()) {
                continue;
            }
            Map<String, String> item = new LinkedHashMap<>();
            item.put("varCode", var.getVarCode());
            if (var.getVarKind() != null) {
                item.put("varKind", var.getVarKind().name());
            }
            if (var.getVarDataType() != null) {
                item.put("varDataType", var.getVarDataType().name());
            }
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> slimFormulas(List<FormulaDef> formulas) {
        if (formulas == null || formulas.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (FormulaDef formula : formulas) {
            if (formula == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("varCode", formula.getVarCode());
            List<Map<String, Object>> lines = new ArrayList<>();
            if (formula.getLines() != null) {
                for (FormulaLine line : formula.getLines()) {
                    if (line == null) {
                        continue;
                    }
                    Map<String, Object> lineItem = new LinkedHashMap<>();
                    lineItem.put("nr", line.getNr());
                    lineItem.put("conditionLeft", line.getConditionLeft());
                    lineItem.put("conditionOperator", line.getConditionOperator());
                    lineItem.put("conditionRight", line.getConditionRight());
                    lineItem.put("expressionResult", line.getExpressionResult());
                    lineItem.put("expressionLeft", line.getExpressionLeft());
                    lineItem.put("expressionOperator", line.getExpressionOperator());
                    lineItem.put("expressionRight", line.getExpressionRight());
                    lines.add(lineItem);
                }
            }
            item.put("lines", lines);
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> slimCoefficients(List<CoefficientDef> coefficients) {
        if (coefficients == null || coefficients.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (CoefficientDef coefficient : coefficients) {
            if (coefficient == null || coefficient.getVarCode() == null || coefficient.getVarCode().isBlank()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("varCode", coefficient.getVarCode());
            List<String> columns = new ArrayList<>();
            if (coefficient.getColumns() != null) {
                for (CoefficientColumn column : coefficient.getColumns()) {
                    if (column != null && column.getVarCode() != null && !column.getVarCode().isBlank()) {
                        columns.add(column.getVarCode());
                    }
                }
            }
            item.put("columns", columns);
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> slimCelRules(List<RuleDto> rules) {
        if (rules == null || rules.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (RuleDto rule : rules) {
            if (rule == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", rule.getCode());
            item.put("name", rule.getName());
            item.put("scopeType", rule.getScopeType() != null ? rule.getScopeType().name() : null);
            item.put("scopeCode", rule.getScopeCode());
            item.put("ruleType", rule.getRuleType() != null ? rule.getRuleType().name() : null);
            item.put("expression", rule.getExpression());
            item.put("message", rule.getMessage());
            result.add(item);
        }
        return result;
    }

    private String loadPrompt(LlmTaskType taskType) {
        return PROMPT_CACHE.computeIfAbsent(taskType, type -> {
            String fileName = "llm/prompts/" + type.name().toLowerCase() + ".txt";
            try {
                ClassPathResource resource = new ClassPathResource(fileName);
                return resource.getContentAsString(StandardCharsets.UTF_8);
            } catch (IOException ex) {
                throw new IllegalStateException("Cannot load prompt: " + fileName, ex);
            }
        });
    }

    private static String nullToEmpty(String value) {
        return value != null ? value : "";
    }
}
