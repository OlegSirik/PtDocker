package ru.pt.product.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.UnprocessableEntityException;
import ru.pt.api.dto.llm.TenantLlmRuntimeConfig;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.ProductSemanticDescription;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.service.llm.TenantLlmConfigService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.ProductSemanticService;
import ru.pt.product.llm.provider.LlmCompletionRequest;
import ru.pt.product.llm.provider.LlmCompletionResult;
import ru.pt.product.llm.provider.LlmGateway;
import ru.pt.product.llm.provider.LlmMessage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM-backed generation and persistence of product semantic profiles.
 */
@Service
public class ProductSemanticServiceImpl implements ProductSemanticService {

    private static final int MAX_TOKENS = 2500;
    private static final String SYSTEM_PROMPT = """
            Ты — эксперт по страховым продуктам.
            Составь семантическое описание продукта для поиска похожих страховых продуктов.
            Анализируй только предоставленную конфигурацию. Не придумывай покрытия,
            исключения, тарифные факторы и условия, которых нет в данных.
            Описывай смысл продукта на бизнес-языке, не копируй технические коды без пояснений.
            Верни только JSON-объект со следующими полями:
            summary: string,
            insuredObject: string,
            policyholder: string,
            coverages: string[],
            exclusions: string[],
            tariffFactors: string[],
            calculationModel: string,
            features: string[],
            searchText: string.
            searchText — компактное, но информативное описание для семантического поиска.
            Не включай маркетинговые обещания и не делай выводов о качестве продукта.
            """;

    private final LobService lobService;
    private final TenantLlmConfigService tenantLlmConfigService;
    private final LlmGateway llmGateway;
    private final ObjectMapper objectMapper;

    public ProductSemanticServiceImpl(
            LobService lobService,
            TenantLlmConfigService tenantLlmConfigService,
            LlmGateway llmGateway,
            ObjectMapper objectMapper) {
        this.lobService = lobService;
        this.tenantLlmConfigService = tenantLlmConfigService;
        this.llmGateway = llmGateway;
        this.objectMapper = objectMapper;
    }

    @Override
    public ProductSemanticDescription generate(
            Long tenantId, ProductVersionModel product) {
        if (product == null) {
            throw new BadRequestException("Product is required");
        }
        LobModel lob = product.getLob() == null ? null : lobService.getByCode(tenantId, product.getLob());
        TenantLlmRuntimeConfig config = tenantLlmConfigService.resolve(tenantId);

        Map<String, Object> source = new LinkedHashMap<>();
        source.put("product", product);
        if (lob != null) {
            source.put("productGroup", lob);
        }

        String input;
        try {
            input = objectMapper.writeValueAsString(source);
        } catch (Exception ex) {
            throw new UnprocessableEntityException("Cannot serialize product configuration for semantic analysis", ex);
        }

        LlmCompletionResult completion = llmGateway.complete(
                new LlmCompletionRequest(List.of(
                        new LlmMessage("system", SYSTEM_PROMPT),
                        new LlmMessage("user", input)
                ), null, 0.1, MAX_TOKENS, true),
                config, null, null);

        if (completion == null || completion.truncated()
                || completion.content() == null || completion.content().isBlank()) {
            throw new UnprocessableEntityException("LLM returned an empty or truncated semantic description");
        }

        try {
            String json = completion.content().trim();
            if (json.startsWith("```")) {
                int firstLineEnd = json.indexOf('\n');
                int closingFence = json.lastIndexOf("```");
                if (firstLineEnd >= 0 && closingFence > firstLineEnd) {
                    json = json.substring(firstLineEnd + 1, closingFence).trim();
                }
            }
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("Expected JSON object");
            }
            ProductSemanticDescription result = objectMapper.treeToValue(root, ProductSemanticDescription.class);
            if (result.getSummary() == null || result.getSummary().isBlank()
                    || result.getSearchText() == null || result.getSearchText().isBlank()) {
                throw new IllegalArgumentException("summary and searchText are required");
            }
            if (result.getCoverages() == null) result.setCoverages(new ArrayList<>());
            if (result.getExclusions() == null) result.setExclusions(new ArrayList<>());
            if (result.getTariffFactors() == null) result.setTariffFactors(new ArrayList<>());
            if (result.getFeatures() == null) result.setFeatures(new ArrayList<>());
            return result;
        } catch (Exception ex) {
            throw new UnprocessableEntityException("Cannot parse semantic description returned by LLM: "
                    + ex.getMessage(), ex);
        }
    }
}
