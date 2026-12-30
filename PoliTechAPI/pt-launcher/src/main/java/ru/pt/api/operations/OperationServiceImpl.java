package ru.pt.api.operations;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.node.ArrayNode;
import ru.pt.api.dto.calculator.CalcVarKind;
import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.calculator.CalculatorTemplate;
import ru.pt.api.dto.calculator.CalculatorVar;
import ru.pt.api.dto.calculator.CoefficientColumn;
import ru.pt.api.dto.calculator.CoefficientDataRow;
import ru.pt.api.dto.calculator.CoefficientDef;
import ru.pt.api.dto.calculator.FormulaDef;
import ru.pt.api.dto.calculator.FormulaLine;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.ForbiddenException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.exception.UnprocessableEntityException;
import ru.pt.api.dto.operations.OperationCatalogResponse;
import ru.pt.api.dto.operations.OperationExecuteResponse;
import ru.pt.api.dto.policy.StdPolicy;
import ru.pt.api.dto.policy.StdPolicyFormat;
import ru.pt.api.dto.product.LobCover;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobSemantic;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.PeriodRule;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.SimilarProductSearchRequest;
import ru.pt.api.dto.product.SimilarProductSearchResult;
import ru.pt.api.dto.product.PvCover;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.ValidatorRule;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.api.dto.refdict.RefDataItemDto;
import ru.pt.api.dto.rules.RuleDto;
import ru.pt.api.dto.rules.RuleScopeType;
import ru.pt.api.dto.rules.RuleType;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.auth.AuthZ;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.calculator.CalculatorService;
import ru.pt.api.service.calculator.CoefficientService;
import ru.pt.api.service.db.RefDictAdminService;
import ru.pt.api.service.product.InsCompanyService;
import ru.pt.api.service.operations.OperationService;
import ru.pt.api.service.policy.StdPolicyFactory;
import ru.pt.api.service.process.ProcessOrchestrator;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.ProductService;
import ru.pt.product.service.SimilarProductSearchService;
import ru.pt.api.service.rules.RuleManagementService;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class OperationServiceImpl implements OperationService {

    private static final Logger log = LoggerFactory.getLogger(OperationServiceImpl.class);

    private final AuthorizationService authorizationService;
    private final LobService lobService;
    private final ProductService productService;
    private final SimilarProductSearchService similarProductSearchService;
    private final CalculatorService calculatorService;
    private final CoefficientService coefficientService;
    private final RuleManagementService ruleManagementService;
    private final RefDictAdminService refDictAdminService;
    private final InsCompanyService insCompanyService;
    private final ProcessOrchestrator processOrchestrator;
    private final StdPolicyFactory stdPolicyFactory;
    private final ObjectMapper objectMapper;

    public OperationServiceImpl(
            AuthorizationService authorizationService,
            LobService lobService,
            ProductService productService,
            SimilarProductSearchService similarProductSearchService,
            CalculatorService calculatorService,
            CoefficientService coefficientService,
            RuleManagementService ruleManagementService,
            RefDictAdminService refDictAdminService,
            InsCompanyService insCompanyService,
            ProcessOrchestrator processOrchestrator,
            StdPolicyFactory stdPolicyFactory,
            ObjectMapper objectMapper) {
        this.authorizationService = authorizationService;
        this.lobService = lobService;
        this.productService = productService;
        this.similarProductSearchService = similarProductSearchService;
        this.calculatorService = calculatorService;
        this.coefficientService = coefficientService;
        this.ruleManagementService = ruleManagementService;
        this.refDictAdminService = refDictAdminService;
        this.insCompanyService = insCompanyService;
        this.processOrchestrator = processOrchestrator;
        this.stdPolicyFactory = stdPolicyFactory;
        this.objectMapper = objectMapper;
    }

    @Override
    public OperationCatalogResponse catalog(AuthenticatedUser user) {
        OperationCatalogResponse response = new OperationCatalogResponse();
        response.setOperations(OperationCatalog.catalogEntries(allowedSpecs(user)));
        return response;
    }

    @Override
    public Map<String, Object> definition(AuthenticatedUser user, String operationId) {
        OperationCatalog.Spec spec = requireAllowed(user, operationId);
        return OperationCatalog.definition(spec);
    }

    @Override
    public OperationExecuteResponse execute(AuthenticatedUser user, String operationId, JsonNode input) {
        try {
            OperationCatalog.Spec spec = requireAllowed(user, operationId);
            JsonNode payload = input == null || input.isNull() ? objectMapper.createObjectNode() : input;
            Object result = switch (spec.operationId()) {
                case "getOperationCatalog" -> catalog(user);
                case "listProductGroups" -> listProductGroups(user);
                case "searchProductGroups" -> searchProductGroups(user, payload);
                case "searchSimilarProducts" -> searchSimilarProducts(user, payload);
                case "getProductGroupContext" -> getProductGroupContext(user, payload);
                case "createProductDraft" -> createProductDraft(user, payload);
                case "getProductContext" -> getProductContext(user, payload);
                case "applyProductChanges" -> applyProductChanges(user, payload);
                case "validateProduct" -> validateProduct(user, payload);
                case "calculateTestQuote" -> calculateTestQuote(user, payload);
                case "publishProductVersion" -> publishProductVersion(user, payload);
                default -> throw new BadRequestException("Unknown operation: " + operationId);
            };
            if ("validateProduct".equals(spec.operationId()) && result instanceof Map<?, ?> map
                    && Boolean.FALSE.equals(map.get("ok"))) {
                @SuppressWarnings("unchecked")
                List<String> issues = (List<String>) map.get("issues");
                return OperationExecuteResponse.invalid(operationId, issues);
            }
            return OperationExecuteResponse.ok(operationId, result);
        } catch (ForbiddenException ex) {
            return OperationExecuteResponse.fail(operationId, "FORBIDDEN", ex.getMessage());
        } catch (NotFoundException ex) {
            return OperationExecuteResponse.fail(operationId, "NOT_FOUND", ex.getMessage());
        } catch (BadRequestException | UnprocessableEntityException | IllegalArgumentException ex) {
            return OperationExecuteResponse.fail(operationId, "BUSINESS_ERROR", ex.getMessage());
        } catch (Exception ex) {
            log.error("Operation {} failed", operationId, ex);
            return OperationExecuteResponse.fail(operationId, "INTERNAL_ERROR", ex.getMessage());
        }
    }

    private List<OperationCatalog.Spec> allowedSpecs(AuthenticatedUser user) {
        List<OperationCatalog.Spec> allowed = new ArrayList<>();
        for (OperationCatalog.Spec spec : OperationCatalog.specs()) {
            if (isAllowed(user, spec)) {
                allowed.add(spec);
            }
        }
        return allowed;
    }

    private OperationCatalog.Spec requireAllowed(AuthenticatedUser user, String operationId) {
        OperationCatalog.Spec spec = OperationCatalog.require(operationId);
        if (spec == null) {
            throw new NotFoundException("Operation not found: " + operationId);
        }
        if (!isAllowed(user, spec)) {
            throw new ForbiddenException("Operation is not allowed: " + operationId);
        }
        return spec;
    }

    private boolean isAllowed(AuthenticatedUser user, OperationCatalog.Spec spec) {
        if (spec.resourceType() == null) {
            return true;
        }
        if (authorizationService.userHasPermition(user, spec.resourceType(), spec.action())
                || authorizationService.userHasPermition(user, spec.resourceType(), AuthZ.Action.ALL)) {
            return true;
        }
        return false;
    }

    private List<Map<String, Object>> listProductGroups(AuthenticatedUser user) {
        List<Map<String, Object>> groups = new ArrayList<>();
        for (LobModel lob : loadActiveLobs(user)) {
            groups.add(productGroupSummary(lob));
        }
        return groups;
    }

    private Map<String, Object> searchProductGroups(AuthenticatedUser user, JsonNode payload) {
        String query = requiredText(payload, "query");
        int limit = payload.hasNonNull("limit") ? Math.max(1, payload.get("limit").asInt()) : 5;
        List<String> tokens = searchTokens(query);
        List<Map<String, Object>> ranked = new ArrayList<>();
        for (LobModel lob : loadActiveLobs(user)) {
            SearchHit hit = scoreProductGroup(user.getTenantId(), lob, query, tokens);
            if (hit.score <= 0 || hit.matchedBy.contains("negativeExample")) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("groupCode", lob.getMpCode());
            item.put("name", lob.getMpName());
            item.put("description", lobDescription(lob));
            item.put("matchedBy", hit.matchedBy);
            item.put("score", hit.score);
            ranked.add(item);
        }
        ranked.sort((left, right) -> Integer.compare(
                ((Number) right.get("score")).intValue(),
                ((Number) left.get("score")).intValue()));
        List<Map<String, Object>> results = new ArrayList<>();
        for (Map<String, Object> item : ranked) {
            item.remove("score");
            results.add(item);
            if (results.size() >= limit) {
                break;
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("query", query);
        result.put("results", results);
        return result;
    }

    private List<SimilarProductSearchResult> searchSimilarProducts(AuthenticatedUser user, JsonNode payload) {
        SimilarProductSearchRequest request = objectMapper.convertValue(payload, SimilarProductSearchRequest.class);
        return similarProductSearchService.searchSimilarProducts(user, request);
    }

    private List<LobModel> loadActiveLobs(AuthenticatedUser user) {
        List<LobModel> lobs = new ArrayList<>();
        for (LobModel summary : lobService.listActiveSummaries(user.getTenantId())) {
            LobModel lob = lobService.getByCode(user.getTenantId(), summary.getMpCode());
            lobs.add(lob != null ? lob : summary);
        }
        return lobs;
    }

    private Map<String, Object> productGroupSummary(LobModel lob) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", lob.getId());
        item.put("code", lob.getMpCode());
        item.put("name", lob.getMpName());
        item.put("description", lobDescription(lob));
        item.put("semantic", semanticMap(lob.getMpSemantic()));
        item.put("phType", lob.getMpPhType());
        item.put("insObjectType", lob.getMpInsObjectType());
        item.put("covers", summarizeCovers(lob.getMpCovers()));
        return item;
    }

    private SearchHit scoreProductGroup(Long tenantId, LobModel lob, String query, List<String> tokens) {
        String normalizedQuery = normalizeSearch(query);
        String code = normalizeSearch(lob.getMpCode());
        String name = normalizeSearch(lob.getMpName());
        String description = normalizeSearch(lobDescription(lob));
        String objectType = normalizeSearch(lob.getMpInsObjectType());
        String phType = normalizeSearch(lob.getMpPhType());
        SearchHit hit = new SearchHit();
        if (!code.isBlank() && (code.equals(normalizedQuery) || normalizedQuery.contains(code))) {
            hit.add(100, "name");
        }
        if (!name.isBlank() && (name.contains(normalizedQuery) || normalizedQuery.contains(name))) {
            hit.add(40, "name");
        }
        hit.add(tokenScore(name, tokens, 12), "name");
        hit.add(tokenScore(description, tokens, 8), "description");
        hit.add(tokenScore(objectType, tokens, 10), "description");
        hit.add(tokenScore(phType, tokens, 4), "description");
        LobSemantic semantic = lob.getMpSemantic();
        if (semantic != null) {
            hit.add(listScore(semantic.getSynonyms(), tokens, normalizedQuery, 16), "synonym");
            hit.add(listScore(semantic.getExamples(), tokens, normalizedQuery, 12), "example");
            int negative = negativeScore(semantic.getNegativeExamples(), tokens, normalizedQuery, positiveLexicon(lob));
            if (negative > 0) {
                hit.score -= negative;
                hit.matchedBy.add("negativeExample");
            }
        }
        if (lob.getMpCovers() != null) {
            for (LobCover cover : lob.getMpCovers()) {
                if (cover == null) {
                    continue;
                }
                hit.add(tokenScore(normalizeSearch(cover.getCoverCode()), tokens, 4), "semantic");
                hit.add(tokenScore(normalizeSearch(cover.getCoverName()), tokens, 6), "semantic");
            }
        }
        if (lob.getMpVars() != null) {
            for (LobVar var : lob.getMpVars()) {
                if (var == null || var.getIsDeleted()) {
                    continue;
                }
                hit.add(tokenScore(normalizeSearch(var.getVarCode()), tokens, 5), "semantic");
                hit.add(tokenScore(normalizeSearch(var.getExample()), tokens, 3), "example");
            }
        }
        Map<String, List<RefDataItemDto>> dictionaries = dictionariesForVars(tenantId, lob.getMpVars());
        for (List<RefDataItemDto> items : dictionaries.values()) {
            if (items == null) {
                continue;
            }
            for (RefDataItemDto item : items) {
                if (item == null) {
                    continue;
                }
                hit.add(tokenScore(normalizeSearch(item.getCode()), tokens, 3), "semantic");
                hit.add(tokenScore(normalizeSearch(item.getName()), tokens, 4), "semantic");
            }
        }
        if (hit.score > 0 && (hit.matchedBy.contains("synonym") || hit.matchedBy.contains("example"))) {
            hit.matchedBy.add("semantic");
        }
        return hit;
    }

    private static String positiveLexicon(LobModel lob) {
        StringBuilder text = new StringBuilder();
        text.append(normalizeSearch(lob.getMpName())).append(' ');
        text.append(normalizeSearch(lob.getMpDescription())).append(' ');
        LobSemantic semantic = lob.getMpSemantic();
        if (semantic != null) {
            if (semantic.getSynonyms() != null) {
                for (String value : semantic.getSynonyms()) {
                    text.append(normalizeSearch(value)).append(' ');
                }
            }
            if (semantic.getExamples() != null) {
                for (String value : semantic.getExamples()) {
                    text.append(normalizeSearch(value)).append(' ');
                }
            }
        }
        return text.toString();
    }

    private static int negativeScore(List<String> values, List<String> tokens, String normalizedQuery, String positiveLexicon) {
        if (values == null || values.isEmpty()) {
            return 0;
        }
        int score = 0;
        for (String value : values) {
            String normalized = normalizeSearch(value);
            if (normalized.isBlank()) {
                continue;
            }
            if (normalizedQuery.contains(normalized)) {
                score += 40;
                continue;
            }
            List<String> distinctive = new ArrayList<>();
            for (String token : searchTokens(normalized)) {
                if (!tokenMatches(positiveLexicon, token)) {
                    distinctive.add(token);
                }
            }
            if (!distinctive.isEmpty() && tokenScore(String.join(" ", tokens), distinctive, 1) > 0) {
                score += 30;
            }
        }
        return score;
    }

    private static int listScore(List<String> values, List<String> tokens, String normalizedQuery, int weight) {
        if (values == null || values.isEmpty()) {
            return 0;
        }
        int score = 0;
        for (String value : values) {
            String normalized = normalizeSearch(value);
            if (normalized.isBlank()) {
                continue;
            }
            if (normalized.contains(normalizedQuery) || normalizedQuery.contains(normalized)) {
                score += weight + 8;
            }
            score += tokenScore(normalized, tokens, weight);
        }
        return score;
    }

    private static Map<String, Object> semanticMap(LobSemantic semantic) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("synonyms", semantic != null && semantic.getSynonyms() != null ? semantic.getSynonyms() : List.of());
        item.put("examples", semantic != null && semantic.getExamples() != null ? semantic.getExamples() : List.of());
        item.put("negativeExamples", semantic != null && semantic.getNegativeExamples() != null
                ? semantic.getNegativeExamples() : List.of());
        return item;
    }

    private static final class SearchHit {
        private int score;
        private final LinkedHashSet<String> matchedBy = new LinkedHashSet<>();

        private void add(int delta, String reason) {
            if (delta <= 0) {
                return;
            }
            score += delta;
            matchedBy.add(reason);
        }
    }

    private static int tokenScore(String haystack, List<String> tokens, int weight) {
        if (haystack == null || haystack.isBlank() || tokens.isEmpty()) {
            return 0;
        }
        int score = 0;
        for (String token : tokens) {
            if (tokenMatches(haystack, token)) {
                score += weight;
            }
        }
        return score;
    }

    private static boolean tokenMatches(String haystack, String token) {
        if (haystack.contains(token)) {
            return true;
        }
        if (token.length() < 5) {
            return false;
        }
        String stem1 = token.substring(0, token.length() - 1);
        if (stem1.length() >= 4 && haystack.contains(stem1)) {
            return true;
        }
        String stem2 = token.substring(0, token.length() - 2);
        return stem2.length() >= 4 && haystack.contains(stem2);
    }

    private static List<String> searchTokens(String query) {
        List<String> tokens = new ArrayList<>();
        for (String raw : normalizeSearch(query).split("[^\\p{L}\\p{N}]+")) {
            if (raw.length() < 3 || SEARCH_STOP_WORDS.contains(raw)) {
                continue;
            }
            tokens.add(raw);
        }
        return tokens;
    }

    private static String normalizeSearch(String value) {
        if (value == null) {
            return "";
        }
        return value.toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
    }

    private static final Set<String> SEARCH_STOP_WORDS = Set.of(
            "для", "или", "при", "что", "это", "как", "без", "под", "над",
            "the", "and", "for", "with", "product", "policy",
            "страхование", "страховой", "страхового", "продукт", "продукта", "полис", "полиса",
            "возраст", "стоимость", "территория", "год", "года", "лет", "years"
    );

    private Map<String, Object> getProductGroupContext(AuthenticatedUser user, JsonNode payload) {
        String groupCode = text(payload, "groupCode");
        if (groupCode == null) {
            throw new BadRequestException("groupCode is required");
        }
        LobModel lob = lobService.getByCode(user.getTenantId(), groupCode);
        if (lob == null) {
            throw new NotFoundException("Product group not found: " + groupCode);
        }
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("id", lob.getId());
        context.put("code", lob.getMpCode());
        context.put("name", lob.getMpName());
        context.put("description", lobDescription(lob));
        context.put("semantic", semanticMap(lob.getMpSemantic()));
        context.put("phType", lob.getMpPhType());
        context.put("insObjectType", lob.getMpInsObjectType());
        context.put("covers", summarizeCovers(lob.getMpCovers()));
        context.put("files", lob.getMpFiles());
        context.put("coefficients", lob.getMpCoefficients());
        context.put("vars", summarizeVars(lob.getMpVars()));
        context.put("calculatorTemplates", summarizeCalculatorTemplates(
                calculatorService.getTemplates(user.getTenantId(), groupCode)));
        context.put("rules", ruleManagementService.list(
                user.getTenantId(), null, RuleScopeType.LOB, groupCode, "ACTIVE"));
        Map<String, List<RefDataItemDto>> dictionaries = dictionariesForVars(user.getTenantId(), lob.getMpVars());
        context.put("dictionaries", dictionaries);
        context.put("constraints", lobConstraints(lob.getMpVars(), dictionaries));
        return context;
    }

    private List<Map<String, Object>> lobConstraints(List<LobVar> vars, Map<String, List<RefDataItemDto>> dictionaries) {
        List<Map<String, Object>> constraints = new ArrayList<>();
        if (vars == null) {
            return constraints;
        }
        for (LobVar var : vars) {
            if (var == null || var.getIsDeleted() || var.getVarList() == null || var.getVarList().isBlank()) {
                continue;
            }
            List<RefDataItemDto> items = dictionaries.get(var.getVarList().trim());
            if (items == null || items.isEmpty()) {
                continue;
            }
            List<String> allowed = new ArrayList<>();
            for (RefDataItemDto item : items) {
                if (item != null && item.getCode() != null) {
                    allowed.add(item.getCode());
                }
            }
            Map<String, Object> constraint = new LinkedHashMap<>();
            constraint.put("varCode", var.getVarCode());
            constraint.put("varName", var.getVarName());
            constraint.put("dictionary", var.getVarList());
            constraint.put("allowedValues", allowed);
            constraints.add(constraint);
        }
        return constraints;
    }

    private List<Map<String, Object>> summarizeVars(List<LobVar> vars) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (vars == null) {
            return result;
        }
        for (LobVar var : vars) {
            if (var == null || var.getVarCode() == null || var.getIsDeleted()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("varCode", var.getVarCode());
            item.put("varName", var.getVarName());
            item.put("varType", var.getVarType());
            item.put("varDataType", var.getVarDataType());
            item.put("varPath", var.getVarPath());
            item.put("varList", var.getVarList());
            item.put("format", var.getFormat());
            item.put("example", var.getExample());
            item.put("isDeleted", var.getIsDeleted());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> summarizeCovers(List<LobCover> covers) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (covers == null) {
            return result;
        }
        for (LobCover cover : covers) {
            if (cover == null || cover.getCoverCode() == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("coverCode", cover.getCoverCode());
            item.put("coverName", cover.getCoverName());
            item.put("risks", cover.getRisks());
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> summarizeCalculatorTemplates(List<CalculatorTemplate> templates) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (templates == null) {
            return result;
        }
        for (CalculatorTemplate template : templates) {
            if (template == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("calculatorId", template.getCalculatorId());
            item.put("calculatorName", template.getCalculatorName());
            CalculatorModel calculator = template.getCalculator();
            if (calculator != null) {
                item.put("llmText", calculator.getLlmText());
                item.put("formulas", calculator.getFormulas());
                item.put("vars", calculator.getVars());
            }
            result.add(item);
        }
        return result;
    }

    private Map<String, List<RefDataItemDto>> dictionariesForVars(Long tenantId, List<LobVar> vars) {
        Map<String, List<RefDataItemDto>> dictionaries = new LinkedHashMap<>();
        if (vars == null) {
            return dictionaries;
        }
        Set<String> codes = new LinkedHashSet<>();
        for (LobVar var : vars) {
            if (var != null && var.getVarList() != null && !var.getVarList().isBlank()) {
                codes.add(var.getVarList().trim());
            }
        }
        for (String dictCode : codes) {
            try {
                dictionaries.put(dictCode, refDictAdminService.listData(tenantId, dictCode));
            } catch (Exception ex) {
                dictionaries.put(dictCode, List.of());
            }
        }
        return dictionaries;
    }

    private static String lobDescription(LobModel lob) {
        if (lob.getMpDescription() != null && !lob.getMpDescription().isBlank()) {
            return lob.getMpDescription().trim();
        }
        StringBuilder text = new StringBuilder();
        text.append("Группа ").append(nullToEmpty(lob.getMpName()));
        if (lob.getMpCode() != null) {
            text.append(" (").append(lob.getMpCode()).append(")");
        }
        text.append(". ");
        if (lob.getMpPhType() != null && !lob.getMpPhType().isBlank()) {
            text.append("Страхователь: ").append(lob.getMpPhType()).append(". ");
        }
        if (lob.getMpInsObjectType() != null && !lob.getMpInsObjectType().isBlank()) {
            text.append("Объект страхования: ").append(lob.getMpInsObjectType()).append(". ");
        }
        List<String> covers = new ArrayList<>();
        boolean hasRating = false;
        if (lob.getMpCovers() != null) {
            for (LobCover cover : lob.getMpCovers()) {
                if (cover == null || cover.getCoverCode() == null) {
                    continue;
                }
                if ("RATING_COVER".equals(cover.getCoverCode())) {
                    hasRating = true;
                }
                String name = cover.getCoverName() != null && !cover.getCoverName().isBlank()
                        ? cover.getCoverName() : cover.getCoverCode();
                covers.add(cover.getCoverCode() + " — " + name);
            }
        }
        if (hasRating) {
            text.append("Обязательное покрытие для расчёта премии: RATING_COVER. ");
        }
        if (!covers.isEmpty()) {
            text.append("Покрытия: ").append(String.join("; ", covers)).append(".");
        }
        return text.toString().trim();
    }

    private Map<String, Object> createProductDraft(AuthenticatedUser user, JsonNode payload) {
        ProductVersionModel model = new ProductVersionModel();
        model.setLob(requiredText(payload, "lob"));
        model.setCode(requiredText(payload, "code"));
        model.setName(requiredText(payload, "name"));
        model.setVersionNo(payload.hasNonNull("versionNo") ? payload.get("versionNo").asLong() : 1L);
        model.setVersionStatus("DEV");
        PeriodRule waitingPeriod = new PeriodRule();
        waitingPeriod.setValidatorType("LIST");
        waitingPeriod.setValidatorValue("P16D");
        model.setWaitingPeriod(waitingPeriod);
        PeriodRule policyTerm = new PeriodRule();
        policyTerm.setValidatorType("LIST");
        policyTerm.setValidatorValue("P1Y");
        model.setPolicyTerm(policyTerm);
        if (payload.hasNonNull("insCompanyId")) {
            model.setInsCompanyId(payload.get("insCompanyId").asLong());
        } else {
            var companies = insCompanyService.getAll(user.getTenantId());
            if (companies != null && !companies.isEmpty() && companies.getFirst().getId() != null) {
                model.setInsCompanyId(companies.getFirst().getId());
            }
        }
        ruleManagementService.suspendForProduct(user.getTenantId(), model.getCode());
        ProductVersionModel created = productService.create(user.getTenantId(), model);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productId", created.getId());
        result.put("versionNo", created.getVersionNo());
        result.put("versionStatus", created.getVersionStatus());
        result.put("code", created.getCode());
        result.put("name", created.getName());
        result.put("lob", created.getLob());
        result.put("lockVersion", created.getLockVersion());
        return result;
    }

    private Map<String, Object> getProductContext(AuthenticatedUser user, JsonNode payload) {
        Long productId = requiredLong(payload, "productId");
        ProductVersionModel product = loadProduct(user, productId, optionalLong(payload, "versionNo"));
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("product", product);
        context.put("celRules", product.getCelRules() != null ? product.getCelRules() : List.of());
        String packageCode = firstPackageCode(product);
        CalculatorModel calculator = calculatorService.getCalculator(
                user.getTenantId(), product.getId(), product.getVersionNo(), packageCode);
        context.put("calculator", calculator);
        context.put("coefficientTables", coefficientTables(calculator));
        return context;
    }

    private Map<String, Object> applyProductChanges(AuthenticatedUser user, JsonNode payload) {
        Long productId = requiredLong(payload, "productId");
        Long versionNo = optionalLong(payload, "versionNo");
        ProductVersionModel product = loadProduct(user, productId, versionNo);
        versionNo = product.getVersionNo();
        JsonNode commands = payload.get("commands");
        if (commands == null || !commands.isArray() || commands.isEmpty()) {
            throw new BadRequestException("commands must be a non-empty array");
        }
        for (JsonNode command : commands) {
            String type = requiredText(command, "type");
            switch (type) {
                case "setVar" -> applySetVar(user, productId, versionNo, command);
                case "addQuoteValidator" -> applyQuoteValidator(user, productId, versionNo, command);
                case "addCelRule" -> applyCelRule(user, productId, versionNo, command);
                case "addCover" -> applyAddCover(user, productId, versionNo, command);
                case "setTariffTable" -> applySetTariffTable(user, productId, versionNo, command);
                case "setRating" -> applySetRating(user, productId, versionNo, command);
                default -> throw new BadRequestException("Unknown command type: " + type);
            }
        }
        return getProductContext(user, payload);
    }

    private void applySetVar(AuthenticatedUser user, Long productId, Long versionNo, JsonNode command) {
        String varCode = requiredText(command, "varCode");
        ProductVersionModel product = productService.getVersion(user.getTenantId(), productId, versionNo);
        PvVar current = findVar(product, varCode);
        if (current == null) {
            throw new NotFoundException("Variable not found: " + varCode);
        }
        PvVar update = copyVar(current);
        if (command.has("isDeleted")) {
            update.setIsDeleted(command.get("isDeleted").asBoolean());
        }
        if (command.has("isTarifFactor")) {
            update.setIsTarifFactor(command.get("isTarifFactor").asBoolean());
        }
        if (command.has("isOptional")) {
            update.setIsOptional(command.get("isOptional").asBoolean());
        }
        if (command.has("varValue")) {
            update.setVarValue(command.get("varValue").asText());
        }
        if (command.has("varList")) {
            update.setVarList(command.get("varList").asText());
        }
        productService.updateVar(user.getTenantId(), productId, versionNo, update);
    }

    private void applyQuoteValidator(AuthenticatedUser user, Long productId, Long versionNo, JsonNode command) {
        ProductVersionModel product = productService.getVersion(user.getTenantId(), productId, versionNo);
        String keyLeft = requiredText(command, "keyLeft");
        String ruleType = requiredText(command, "ruleType");
        String valueRight = command.hasNonNull("valueRight") ? command.get("valueRight").asText() : "";
        if ("NOT_NULL".equals(ruleType)) {
            valueRight = "";
        }
        if (findVar(product, keyLeft) == null) {
            throw new BadRequestException("Quote validator keyLeft must be a product varCode: " + keyLeft);
        }
        if (valueRight.startsWith("const_")) {
            throw new BadRequestException("Quote validator valueRight must be a literal value, not CONST " + valueRight);
        }
        ValidatorRule existing = null;
        if (product.getQuoteValidator() != null) {
            existing = product.getQuoteValidator().stream()
                    .filter(rule -> Objects.equals(rule.getKeyLeft(), keyLeft)
                            && Objects.equals(rule.getRuleType(), ruleType))
                    .findFirst()
                    .orElse(null);
        }
        if (existing != null && Objects.equals(nullToEmpty(existing.getValueRight()), valueRight)) {
            return;
        }
        if (existing != null) {
            productService.deleteValidator(user.getTenantId(), productId, versionNo, existing);
            product = productService.getVersion(user.getTenantId(), productId, versionNo);
        }
        int nextNr = existing != null && existing.getLineNr() != null ? existing.getLineNr() : 1;
        if (existing == null && product.getQuoteValidator() != null) {
            nextNr = product.getQuoteValidator().stream()
                    .map(ValidatorRule::getLineNr)
                    .filter(Objects::nonNull)
                    .max(Integer::compareTo)
                    .orElse(0) + 1;
        }
        ValidatorRule rule = new ValidatorRule();
        rule.setLineNr(nextNr);
        rule.setKeyLeft(keyLeft);
        rule.setRuleType(ruleType);
        rule.setValueRight(valueRight);
        rule.setKeyRightCustomValue(true);
        rule.setUpdatable(true);
        rule.setValidatorType("QUOTE");
        rule.setErrorText(command.hasNonNull("errorText")
                ? command.get("errorText").asText()
                : "Проверка " + keyLeft + " не пройдена");
        if (command.hasNonNull("dataType")) {
            rule.setDataType(command.get("dataType").asText());
        }
        productService.addValidator(user.getTenantId(), productId, versionNo, rule);
    }

    private void applyCelRule(AuthenticatedUser user, Long productId, Long versionNo, JsonNode command) {
        ProductVersionModel product = loadProduct(user, productId, versionNo);
        RuleDto dto = new RuleDto();
        dto.setCode(requiredText(command, "code"));
        dto.setName(requiredText(command, "name"));
        dto.setScopeType(RuleScopeType.PRODUCT);
        dto.setScopeCode(product.getCode());
        dto.setRuleType(parseRuleType(text(command, "ruleType")));
        dto.setPriority(command.hasNonNull("priority") ? command.get("priority").asInt() : 100);
        dto.setRecordStatus("ACTIVE");
        dto.setExpressionLanguage("CEL");
        dto.setExpression(requiredText(command, "expression"));
        dto.setMessage(requiredText(command, "message"));
        String llmText = text(command, "llmText");
        dto.setLlmText(llmText != null && !llmText.isBlank() ? llmText : dto.getName());

        RuleDto existing = findProductCelRule(user.getTenantId(), product.getCode(), dto.getCode());
        if (existing != null) {
            dto.setId(existing.getId());
            ruleManagementService.update(user.getTenantId(), existing.getId(), dto);
            return;
        }
        ruleManagementService.create(user.getTenantId(), dto);
    }

    private RuleDto findProductCelRule(Long tenantId, String productCode, String code) {
        for (RuleDto rule : ruleManagementService.list(
                tenantId, null, RuleScopeType.PRODUCT, productCode, "ACTIVE")) {
            if (rule != null && code.equals(rule.getCode())) {
                return rule;
            }
        }
        return null;
    }

    private static RuleType parseRuleType(String value) {
        if (value == null || value.isBlank()) {
            return RuleType.PRE_QUOTE_VALIDATION;
        }
        try {
            return RuleType.valueOf(value.trim());
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown ruleType: " + value);
        }
    }

    private static boolean hasProductConstraintRules(ProductVersionModel product) {
        if (product.getCelRules() == null || product.getCode() == null) {
            return false;
        }
        for (RuleDto rule : product.getCelRules()) {
            if (rule == null || rule.getRuleType() == null || !rule.getRuleType().isValidation()) {
                continue;
            }
            if (rule.getScopeType() == RuleScopeType.PRODUCT
                    && product.getCode().equals(rule.getScopeCode())) {
                return true;
            }
        }
        return false;
    }

    private void applyAddCover(AuthenticatedUser user, Long productId, Long versionNo, JsonNode command) {
        String packageCode = command.hasNonNull("packageCode") ? command.get("packageCode").asText() : "0";
        String coverCode = requiredText(command, "coverCode");
        ProductVersionModel product = productService.getVersion(user.getTenantId(), productId, versionNo);
        if (hasCover(product, packageCode, coverCode)) {
            return;
        }
        PvCover cover = new PvCover();
        cover.setCode(coverCode);
        cover.setIsMandatory(!command.has("isMandatory") || command.get("isMandatory").asBoolean());
        cover.setSumInsuredMode(command.hasNonNull("sumInsuredMode")
                ? command.get("sumInsuredMode").asText() : "CALCULATED");
        cover.setPremiumMode(command.hasNonNull("premiumMode")
                ? command.get("premiumMode").asText() : "CALCULATED");
        cover.setDeductibleMode("NONE");
        productService.addCover(user.getTenantId(), productId, versionNo, packageCode, cover);
    }

    private void applySetTariffTable(AuthenticatedUser user, Long productId, Long versionNo, JsonNode command) {
        String packageCode = command.hasNonNull("packageCode") ? command.get("packageCode").asText() : "0";
        String varCode = requiredText(command, "varCode");
        JsonNode columnsNode = command.get("columns");
        JsonNode rowsNode = command.get("rows");
        if (columnsNode == null || !columnsNode.isArray() || columnsNode.isEmpty() || columnsNode.size() > 10) {
            throw new BadRequestException("setTariffTable.columns must contain 1 to 10 items");
        }
        if (rowsNode == null || !rowsNode.isArray() || rowsNode.isEmpty()) {
            throw new BadRequestException("setTariffTable.rows is required");
        }

        ProductVersionModel product = productService.getVersion(user.getTenantId(), productId, versionNo);
        CalculatorModel calculator = calculatorService.getCalculator(
                user.getTenantId(), productId, versionNo, packageCode);
        if (calculator == null) {
            calculator = calculatorService.createCalculator(
                    user.getTenantId(), productId, versionNo, packageCode, null);
        }

        List<CoefficientColumn> columns = new ArrayList<>();
        int index = 1;
        for (JsonNode columnNode : columnsNode) {
            CoefficientColumn column = new CoefficientColumn();
            String factorCode = requiredText(columnNode, "varCode");
            ensureTariffFactor(user, product, calculator, factorCode);
            product = productService.getVersion(user.getTenantId(), productId, versionNo);
            column.setVarCode(factorCode);
            column.setVarDataType(resolveColumnDataType(product, calculator, factorCode, text(columnNode, "varDataType")));
            column.setNr(columnNode.hasNonNull("nr") ? columnNode.get("nr").asInt() : index);
            column.setConditionOperator(normalizeConditionOperator(requiredText(columnNode, "conditionOperator")));
            column.setSortOrder(columnNode.hasNonNull("sortOrder") ? columnNode.get("sortOrder").asText() : "NONE");
            columns.add(column);
            index++;
        }

        CoefficientDef coefficient = new CoefficientDef();
        coefficient.setVarCode(varCode);
        coefficient.setVarName(command.hasNonNull("varName") ? command.get("varName").asText() : varCode);
        coefficient.setAltVarCode(text(command, "altVarCode"));
        if (command.has("altVarValue") && !command.get("altVarValue").isNull()) {
            coefficient.setAltVarValue(command.get("altVarValue").decimalValue());
        }
        coefficient.setErrorTextIfNotFound(text(command, "errorTextIfNotFound"));
        String resultAggregate = text(command, "resultAggregate");
        if (resultAggregate != null && !resultAggregate.isBlank()) {
            coefficient.setResultAggregate(resultAggregate.trim());
        }
        coefficient.setColumns(columns);

        if (calculator.getCoefficients() == null) {
            calculator.setCoefficients(new ArrayList<>());
        }
        calculator.getCoefficients().removeIf(existing -> existing != null && varCode.equals(existing.getVarCode()));
        calculator.getCoefficients().add(coefficient);

        CalculatorModel savedCalculator = calculatorService.updateCalculator(
                user.getTenantId(), productId, product.getCode(), versionNo, packageCode, calculator);
        Long calculatorId = savedCalculator != null ? savedCalculator.getId() : calculator.getId();
        if (calculatorId == null) {
            throw new BadRequestException("Calculator id is missing after setTariffTable");
        }

        List<CoefficientDataRow> rows = new ArrayList<>();
        for (JsonNode rowNode : rowsNode) {
            JsonNode valuesNode = rowNode.get("conditionValue");
            if (valuesNode == null || !valuesNode.isArray()) {
                throw new BadRequestException("setTariffTable.rows.conditionValue is required");
            }
            if (valuesNode.size() != columns.size()) {
                throw new BadRequestException("conditionValue size must match columns size");
            }
            if (!rowNode.has("resultValue") || rowNode.get("resultValue").isNull()) {
                throw new BadRequestException("setTariffTable.rows.resultValue is required");
            }
            CoefficientDataRow row = new CoefficientDataRow();
            List<String> conditionValue = new ArrayList<>();
            for (JsonNode valueNode : valuesNode) {
                conditionValue.add(valueNode == null || valueNode.isNull() ? null : valueNode.asText());
            }
            row.setConditionValue(conditionValue);
            row.setResultValue(rowNode.get("resultValue").decimalValue());
            rows.add(row);
        }
        coefficientService.replaceTable(calculatorId, varCode, rows);

        if (product.getPackages() != null) {
            product.getPackages().stream()
                    .filter(pkg -> packageCode.equals(pkg.getCode()))
                    .findFirst()
                    .ifPresent(pkg -> {
                        pkg.setCalculatorId(calculatorId);
                        productService.updatePackage(user.getTenantId(), productId, versionNo, pkg);
                    });
        }
    }

    private void applySetRating(AuthenticatedUser user, Long productId, Long versionNo, JsonNode command) {
        String packageCode = command.hasNonNull("packageCode") ? command.get("packageCode").asText() : "0";
        ProductVersionModel product = productService.getVersion(user.getTenantId(), productId, versionNo);
        CalculatorModel calculator = calculatorService.getCalculator(
                user.getTenantId(), productId, versionNo, packageCode);
        if (calculator == null) {
            calculator = calculatorService.createCalculator(
                    user.getTenantId(), productId, versionNo, packageCode, null);
        }
        if (command.has("constants") && command.get("constants").isArray()) {
            for (JsonNode constant : command.get("constants")) {
                upsertConst(calculator, requiredText(constant, "varCode"),
                        constant.hasNonNull("varName") ? constant.get("varName").asText() : constant.get("varCode").asText(),
                        requiredText(constant, "varValue"));
            }
        }
        FormulaDef formula = calculator.getFormulas() == null || calculator.getFormulas().isEmpty()
                ? new FormulaDef() : calculator.getFormulas().getFirst();
        formula.setVarCode("pkg" + packageCode + "_formula");
        formula.setVarName("Calculator for package:" + packageCode);
        List<FormulaLine> lines = new ArrayList<>();
        JsonNode formulaLines = command.get("lines");
        if (formulaLines == null || !formulaLines.isArray() || formulaLines.isEmpty()) {
            throw new BadRequestException("setRating.lines is required");
        }
        long nr = 1;
        for (JsonNode lineNode : formulaLines) {
            FormulaLine line = new FormulaLine();
            line.setNr(lineNode.hasNonNull("nr") ? lineNode.get("nr").asLong() : nr);
            line.setConditionLeft(text(lineNode, "conditionLeft"));
            line.setConditionOperator(text(lineNode, "conditionOperator"));
            line.setConditionRight(text(lineNode, "conditionRight"));
            line.setExpressionResult(text(lineNode, "expressionResult"));
            line.setExpressionLeft(text(lineNode, "expressionLeft"));
            line.setExpressionOperator(text(lineNode, "expressionOperator"));
            line.setExpressionRight(text(lineNode, "expressionRight"));
            line.setPostProcessor(text(lineNode, "postProcessor"));
            lines.add(line);
            nr++;
        }
        formula.setLines(lines);
        calculator.setFormulas(List.of(formula));
        CalculatorModel savedCalculator = calculatorService.updateCalculator(
                user.getTenantId(), productId, product.getCode(), versionNo, packageCode, calculator);
        Long calculatorId = savedCalculator != null ? savedCalculator.getId() : calculator.getId();
        if (product.getPackages() != null) {
            product.getPackages().stream()
                    .filter(pkg -> packageCode.equals(pkg.getCode()))
                    .findFirst()
                    .ifPresent(pkg -> {
                        pkg.setCalculatorId(calculatorId);
                        productService.updatePackage(user.getTenantId(), productId, versionNo, pkg);
                    });
        }
    }

    private Map<String, Object> validateProduct(AuthenticatedUser user, JsonNode payload) {
        Long productId = requiredLong(payload, "productId");
        ProductVersionModel product = loadProduct(user, productId, optionalLong(payload, "versionNo"));
        List<String> issues = new ArrayList<>();
        if (!"DEV".equalsIgnoreCase(product.getVersionStatus())) {
            issues.add("Версия продукта должна быть DEV");
        }
        if (product.getPackages() == null || product.getPackages().isEmpty()) {
            issues.add("Нет пакетов");
        } else {
            PvPackage pkg = product.getPackages().getFirst();
            if (pkg.getCovers() == null || pkg.getCovers().isEmpty()) {
                issues.add("В пакете нет покрытий");
            }
            CalculatorModel calculator = calculatorService.getCalculator(
                    user.getTenantId(), product.getId(), product.getVersionNo(), pkg.getCode());
            if (calculator == null || calculator.getFormulas() == null || calculator.getFormulas().isEmpty()
                    || calculator.getFormulas().getFirst().getLines() == null
                    || calculator.getFormulas().getFirst().getLines().isEmpty()) {
                issues.add("Не задан калькулятор пакета");
            }
        }
        if (!hasProductConstraintRules(product)) {
            issues.add("Нет продуктовых ограничений celRules");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", issues.isEmpty());
        result.put("issues", issues);
        result.put("productId", product.getId());
        result.put("versionNo", product.getVersionNo());
        result.put("versionStatus", product.getVersionStatus());
        return result;
    }

    private Map<String, Object> calculateTestQuote(AuthenticatedUser user, JsonNode payload) throws Exception {
        Long productId = requiredLong(payload, "productId");
        ProductVersionModel product = loadProduct(user, productId, optionalLong(payload, "versionNo"));
        String json;
        if (payload.has("policy") && payload.get("policy").isObject()) {
            json = objectMapper.writeValueAsString(payload.get("policy"));
        } else {
            json = productService.getJsonExampleQuote(user.getTenantId(), product.getId(), product.getVersionNo());
        }
        ObjectNode policy = (ObjectNode) objectMapper.readTree(json);
        policy.put("productCode", product.getCode());
        String packageCode = payload.hasNonNull("packageCode") ? payload.get("packageCode").asText() : firstPackageCode(product);
        firstInsuredObject(policy).put("packageCode", packageCode);
        overlayQuoteVars(product, policy, payload);
        applyCompatibilityQuoteFields(product, policy, payload);
        StdPolicy stdPolicy = stdPolicyFactory.build(StdPolicyFormat.INSURANCE_CONTRACT, objectMapper.writeValueAsString(policy));
        StdPolicy quoted = processOrchestrator.quoteDev(stdPolicy);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("premium", quoted.getPremium());
        result.put("policy", objectMapper.readTree(quoted.toJson()));
        result.put("productId", product.getId());
        result.put("versionNo", product.getVersionNo());
        return result;
    }

    private void overlayQuoteVars(ProductVersionModel product, ObjectNode policy, JsonNode payload) {
        JsonNode vars = payload.get("vars");
        if (vars == null || !vars.isObject()) {
            return;
        }
        Iterator<Map.Entry<String, JsonNode>> fields = vars.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> field = fields.next();
            applyVarValue(product, policy, field.getKey(), field.getValue());
        }
    }

    private void applyCompatibilityQuoteFields(ProductVersionModel product, ObjectNode policy, JsonNode payload) {
        if (payload.has("devicePrice")) {
            applyVarValue(product, policy, "io_device_devicePrice", payload.get("devicePrice"));
        }
        if (payload.has("tradeMark")) {
            applyVarValue(product, policy, "io_device_tradeMark", payload.get("tradeMark"));
        }
        if (payload.has("deviceTypeCode")) {
            applyVarValue(product, policy, "io_device_typeCode", payload.get("deviceTypeCode"));
        }
        if (payload.has("age")) {
            applyAgeValue(product, policy, "ph_age_issue", payload.get("age").asInt());
        }
    }

    private void applyVarValue(ProductVersionModel product, ObjectNode policy, String varCode, JsonNode value) {
        if (varCode == null || varCode.isBlank() || value == null || value.isNull()) {
            return;
        }
        if (isAgeVar(varCode, findVar(product, varCode))) {
            applyAgeValue(product, policy, varCode, value.asInt());
            return;
        }
        PvVar var = findVar(product, varCode);
        String path = var != null ? var.getVarPath() : null;
        if (path == null || path.isBlank()) {
            path = fallbackPath(varCode);
        }
        setByPath(policy, path, value);
    }

    private void applyAgeValue(ProductVersionModel product, ObjectNode policy, String varCode, int age) {
        PvVar var = findVar(product, varCode);
        String birthPath = "policyHolder.person.birthDate";
        if (var != null && var.getVarPath() != null && var.getVarPath().contains("insuredObjects")) {
            birthPath = "insuredObjects[0].person.birthDate";
        } else if (varCode != null && varCode.startsWith("io_age")) {
            birthPath = "insuredObjects[0].person.birthDate";
        }
        java.time.LocalDate issueDate = java.time.LocalDate.now();
        if (policy.hasNonNull("issueDate") && policy.get("issueDate").asText().length() >= 10) {
            issueDate = java.time.LocalDate.parse(policy.get("issueDate").asText().substring(0, 10));
        }
        setByPath(policy, birthPath, objectMapper.getNodeFactory().textNode(issueDate.minusYears(age).toString()));
    }

    private static boolean isAgeVar(String varCode, PvVar var) {
        if ("age".equals(varCode) || "ph_age_issue".equals(varCode) || "io_age_issue".equals(varCode)) {
            return true;
        }
        return var != null && var.getVarPath() != null && var.getVarPath().endsWith("ageAtIssueDate");
    }

    private static String fallbackPath(String varCode) {
        return switch (varCode) {
            case "io_device_devicePrice" -> "insuredObjects[0].device.devicePrice";
            case "io_device_tradeMark" -> "insuredObjects[0].device.tradeMark";
            case "io_device_typeCode" -> "insuredObjects[0].device.deviceTypeCode";
            default -> null;
        };
    }

    private void setByPath(ObjectNode root, String varPath, JsonNode value) {
        if (root == null || varPath == null || varPath.isBlank() || "*".equals(varPath)
                || "null".equals(varPath) || varPath.contains("?") || value == null || value.isNull()) {
            return;
        }
        String path = varPath.startsWith("$.") ? varPath.substring(2) : varPath;
        List<Object> tokens = pathTokens(path);
        if (tokens.isEmpty()) {
            return;
        }
        JsonNode current = root;
        for (int i = 0; i < tokens.size() - 1; i++) {
            Object token = tokens.get(i);
            Object next = tokens.get(i + 1);
            current = childNode(current, token, next instanceof Integer);
            if (current == null) {
                return;
            }
        }
        Object last = tokens.get(tokens.size() - 1);
        putLeaf(current, last, value);
    }

    private static List<Object> pathTokens(String path) {
        List<Object> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (int i = 0; i < path.length(); i++) {
            char ch = path.charAt(i);
            if (ch == '.') {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else if (ch == '[') {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
                int end = path.indexOf(']', i);
                if (end < 0) {
                    return List.of();
                }
                String index = path.substring(i + 1, end);
                try {
                    tokens.add(Integer.parseInt(index));
                } catch (NumberFormatException ex) {
                    return List.of();
                }
                i = end;
            } else {
                current.append(ch);
            }
        }
        if (!current.isEmpty()) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    private JsonNode childNode(JsonNode current, Object token, boolean nextIsIndex) {
        if (token instanceof Integer index) {
            if (!(current instanceof ArrayNode array)) {
                return null;
            }
            while (array.size() <= index) {
                array.addObject();
            }
            return array.get(index);
        }
        if (!(current instanceof ObjectNode object)) {
            return null;
        }
        String name = String.valueOf(token);
        JsonNode child = object.get(name);
        if (child == null || child.isNull() || (nextIsIndex && !child.isArray()) || (!nextIsIndex && !child.isObject())) {
            child = nextIsIndex ? object.putArray(name) : object.putObject(name);
        }
        return child;
    }

    private void putLeaf(JsonNode current, Object token, JsonNode value) {
        if (token instanceof Integer index) {
            if (current instanceof ArrayNode array) {
                while (array.size() <= index) {
                    array.addNull();
                }
                array.set(index, value);
            }
            return;
        }
        if (current instanceof ObjectNode object) {
            object.set(String.valueOf(token), value);
        }
    }

    private Map<String, Object> publishProductVersion(AuthenticatedUser user, JsonNode payload) {
        Long productId = requiredLong(payload, "productId");
        Long versionNo = requiredLong(payload, "versionNo");
        ProductVersionModel published = productService.publishToProd(user.getTenantId(), productId, versionNo);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productId", published.getId());
        result.put("versionNo", published.getVersionNo());
        result.put("versionStatus", published.getVersionStatus());
        return result;
    }

    private ProductVersionModel loadProduct(AuthenticatedUser user, Long productId, Long versionNo) {
        if (versionNo != null) {
            return productService.getVersion(user.getTenantId(), productId, versionNo);
        }
        return productService.getProduct(user.getTenantId(), productId, true);
    }

    private static String firstPackageCode(ProductVersionModel product) {
        if (product.getPackages() != null && !product.getPackages().isEmpty()
                && product.getPackages().getFirst().getCode() != null) {
            return product.getPackages().getFirst().getCode();
        }
        return "0";
    }

    private ObjectNode firstInsuredObject(ObjectNode policy) {
        if (!policy.has("insuredObjects") || !policy.get("insuredObjects").isArray()
                || policy.get("insuredObjects").isEmpty()) {
            policy.putArray("insuredObjects").addObject();
        }
        return (ObjectNode) policy.get("insuredObjects").get(0);
    }

    private static PvVar findVar(ProductVersionModel product, String varCode) {
        if (product.getVars() == null) {
            return null;
        }
        return product.getVars().stream()
                .filter(var -> var != null && varCode.equals(var.getVarCode()))
                .findFirst()
                .orElse(null);
    }

    private static PvVar copyVar(PvVar source) {
        PvVar copy = new PvVar();
        copy.setVarCode(source.getVarCode());
        copy.setVarName(source.getVarName());
        copy.setVarPath(source.getVarPath());
        copy.setVarType(source.getVarType());
        copy.setVarDataType(source.getVarDataType());
        copy.setVarValue(source.getVarValue());
        copy.setVarList(source.getVarList());
        copy.setFormat(source.getFormat());
        copy.setExample(source.getExample());
        copy.setIsDeleted(source.getIsDeleted());
        copy.setIsTarifFactor(source.getIsTarifFactor());
        copy.setIsOptional(source.getIsOptional());
        return copy;
    }

    private static boolean hasCover(ProductVersionModel product, String packageCode, String coverCode) {
        if (product.getPackages() == null) {
            return false;
        }
        return product.getPackages().stream()
                .filter(pkg -> packageCode.equals(pkg.getCode()) && pkg.getCovers() != null)
                .flatMap(pkg -> pkg.getCovers().stream())
                .anyMatch(cover -> coverCode.equals(cover.getCode()));
    }

    private Map<String, List<CoefficientDataRow>> coefficientTables(CalculatorModel calculator) {
        Map<String, List<CoefficientDataRow>> tables = new LinkedHashMap<>();
        if (calculator == null || calculator.getId() == null || calculator.getCoefficients() == null) {
            return tables;
        }
        for (CoefficientDef coefficient : calculator.getCoefficients()) {
            if (coefficient == null || coefficient.getVarCode() == null) {
                continue;
            }
            tables.put(coefficient.getVarCode(), coefficientService.getTable(calculator.getId(), coefficient.getVarCode()));
        }
        return tables;
    }

    private void ensureTariffFactor(
            AuthenticatedUser user,
            ProductVersionModel product,
            CalculatorModel calculator,
            String varCode) {
        PvVar productVar = findVar(product, varCode);
        if (productVar != null && !productVar.getIsDeleted()) {
            if (!productVar.getIsTarifFactor()) {
                PvVar update = copyVar(productVar);
                update.setIsTarifFactor(true);
                productService.updateVar(user.getTenantId(), product.getId(), product.getVersionNo(), update);
            }
            return;
        }
        boolean calculatorHasVar = calculator.getVars() != null && calculator.getVars().stream()
                .anyMatch(var -> var != null && varCode.equals(var.getVarCode()));
        if (!calculatorHasVar) {
            throw new BadRequestException("Tariff factor not found: " + varCode);
        }
    }

    private static String resolveColumnDataType(
            ProductVersionModel product,
            CalculatorModel calculator,
            String varCode,
            String requestedType) {
        PvVar productVar = findVar(product, varCode);
        if (productVar != null && productVar.getVarDataType() != null) {
            return productVar.getVarDataType().name();
        }
        if (calculator.getVars() != null) {
            for (CalculatorVar var : calculator.getVars()) {
                if (var != null && varCode.equals(var.getVarCode()) && var.getVarDataType() != null) {
                    return var.getVarDataType().name();
                }
            }
        }
        if (requestedType != null && !requestedType.isBlank()) {
            return requestedType.trim().toUpperCase(Locale.ROOT);
        }
        return "NUMBER";
    }

    private static String normalizeConditionOperator(String operator) {
        String normalized = operator.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "=", ">", "<", ">=", "<=", "<>", "LIKE", "IN" -> normalized;
            default -> throw new BadRequestException("Unsupported conditionOperator: " + operator);
        };
    }

    private static void upsertConst(CalculatorModel calculator, String varCode, String varName, String varValue) {
        if (calculator.getVars() == null) {
            calculator.setVars(new ArrayList<>());
        }
        CalculatorVar existing = calculator.getVars().stream()
                .filter(var -> varCode.equals(var.getVarCode()))
                .findFirst()
                .orElse(null);
        if (existing == null) {
            CalculatorVar created = new CalculatorVar(varCode, varName, CalcVarKind.CONST, VarDataType.NUMBER);
            created.setVarValue(varValue);
            calculator.getVars().add(created);
        } else {
            existing.setVarKind(CalcVarKind.CONST);
            existing.setVarValue(varValue);
        }
    }

    private static String requiredText(JsonNode node, String field) {
        String value = text(node, field);
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " is required");
        }
        return value;
    }

    private static String text(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        return node.get(field).asText();
    }

    private static Long requiredLong(JsonNode node, String field) {
        Long value = optionalLong(node, field);
        if (value == null) {
            throw new BadRequestException(field + " is required");
        }
        return value;
    }

    private static Long optionalLong(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        return node.get(field).asLong();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
