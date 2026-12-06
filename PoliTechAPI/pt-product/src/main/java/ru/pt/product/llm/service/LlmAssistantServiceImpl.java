package ru.pt.product.llm.service;

import org.springframework.stereotype.Service;
import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.llm.LlmAssistRequest;
import ru.pt.api.dto.llm.LlmAssistResponse;
import ru.pt.api.dto.llm.LlmCalculatorAssistRequest;
import ru.pt.api.dto.llm.LlmCalculatorAssistResponse;
import ru.pt.api.dto.llm.LlmLobAssistRequest;
import ru.pt.api.dto.llm.LlmRefDictAssistRequest;
import ru.pt.api.dto.llm.LlmSchemaAssistRequest;
import ru.pt.api.dto.llm.LlmTaskType;
import ru.pt.api.dto.llm.LlmUsage;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.llm.TenantLlmRuntimeConfig;
import ru.pt.api.dto.refdict.RefDataItemDto;
import ru.pt.api.dto.refdict.RefDictDto;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.db.RefDictAdminService;
import ru.pt.api.service.llm.TenantLlmConfigService;
import ru.pt.api.service.product.LlmAssistantService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.ProductService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.product.llm.processor.LlmProcessedResult;
import ru.pt.product.llm.processor.LlmResponseProcessor;
import ru.pt.product.llm.processor.LlmResponseProcessorRegistry;
import ru.pt.product.llm.prompt.PromptAssembler;
import ru.pt.product.llm.prompt.VarsContextFormatter;
import ru.pt.product.llm.provider.LlmCompletionRequest;
import ru.pt.product.llm.provider.LlmCompletionResult;
import ru.pt.product.llm.provider.LlmGateway;
import ru.pt.product.llm.provider.LlmMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class LlmAssistantServiceImpl implements LlmAssistantService {

    private static final int DEFAULT_MAX_TOKENS = 4096;
    /** Calculator JSON used to require a full echo and hit the 4k ceiling mid-string. */
    private static final int CALCULATOR_MAX_TOKENS = 16384;
    private static final String TRUNCATION_ERROR =
            "Ответ LLM обрезан по лимиту токенов. Упростите запрос или сократите калькулятор; "
                    + "модель должна возвращать только изменения (дельта), не полную копию.";

    private final ProductService productService;
    private final LobService lobService;
    private final SchemaService schemaService;
    private final PromptAssembler promptAssembler;
    private final VarsContextFormatter varsContextFormatter;
    private final LlmGateway llmGateway;
    private final LlmResponseProcessorRegistry processorRegistry;
    private final LlmExchangeLogService exchangeLogService;
    private final TenantLlmConfigService tenantLlmConfigService;
    private final LlmCalculatorApplicator calculatorApplicator;
    private final RefDictAdminService refDictAdminService;

    public LlmAssistantServiceImpl(
            ProductService productService,
            LobService lobService,
            SchemaService schemaService,
            PromptAssembler promptAssembler,
            VarsContextFormatter varsContextFormatter,
            LlmGateway llmGateway,
            LlmResponseProcessorRegistry processorRegistry,
            LlmExchangeLogService exchangeLogService,
            TenantLlmConfigService tenantLlmConfigService,
            LlmCalculatorApplicator calculatorApplicator,
            RefDictAdminService refDictAdminService) {
        this.productService = productService;
        this.lobService = lobService;
        this.schemaService = schemaService;
        this.promptAssembler = promptAssembler;
        this.varsContextFormatter = varsContextFormatter;
        this.llmGateway = llmGateway;
        this.processorRegistry = processorRegistry;
        this.exchangeLogService = exchangeLogService;
        this.tenantLlmConfigService = tenantLlmConfigService;
        this.calculatorApplicator = calculatorApplicator;
        this.refDictAdminService = refDictAdminService;
    }

    @Override
    public LlmAssistResponse assist(LlmAssistRequest request, AuthenticatedUser user) {
        validateRequest(request);
        ProductVersionModel product = productService.getVersion(
                user.getTenantId(),
                request.getProductId(),
                request.getVersionNo());

        List<LlmMessage> messages;
        if (request.getTaskType() == LlmTaskType.PACKAGE) {
            LobModel lob = product.getLob() != null && !product.getLob().isBlank()
                    ? lobService.getByCode(user.getTenantId(), product.getLob())
                    : null;
            messages = promptAssembler.assembleForPackages(
                    request.getUserMessage(),
                    product,
                    lob);
        } else {
            messages = promptAssembler.assemble(
                    request.getTaskType(),
                    request.getUserMessage(),
                    product,
                    user.getTenantId());
        }

        Set<String> knownVarCodes = varsContextFormatter.varCodes(product.getVars());
        return completeAndProcess(request, product, messages, knownVarCodes, user);
    }

    @Override
    public LlmAssistResponse assistLob(LlmLobAssistRequest request, AuthenticatedUser user) {
        validateLobRequest(request);
        String lobCode = request.getLobCode().trim();
        LobModel lob = lobService.getByCode(user.getTenantId(), lobCode);
        if (lob == null) {
            throw new NotFoundException("LOB not found: " + lobCode);
        }

        List<PvVar> vars = lobVarsToPvVars(lob);
        List<LlmMessage> messages = promptAssembler.assembleForLob(
                request.getTaskType(),
                request.getUserMessage(),
                lob.getMpCode(),
                lob.getMpName(),
                vars,
                user.getTenantId());

        Set<String> knownVarCodes = varsContextFormatter.varCodes(vars);
        return completeAndProcessLob(request, lob, messages, knownVarCodes, vars, user);
    }

    @Override
    public LlmAssistResponse assistSchema(LlmSchemaAssistRequest request, AuthenticatedUser user) {
        validateSchemaRequest(request);
        String contractCode = request.getContractCode().trim();
        List<LobVar> schemaVars = schemaService.getAttributes(user.getTenantId(), contractCode);
        if (schemaVars == null) {
            schemaVars = List.of();
        }

        List<String> existingRefCodes = refDictAdminService.listDicts(user.getTenantId()).stream()
                .map(RefDictDto::getCode)
                .toList();
        String existingRefdictsText = varsContextFormatter.formatExistingRefdicts(existingRefCodes);

        List<LlmMessage> messages = promptAssembler.assembleForSchema(
                request.getUserMessage().trim(),
                contractCode,
                schemaVars,
                request.getParentVarCode(),
                existingRefdictsText);

        Set<String> knownVarCodes = varsContextFormatter.schemaVarCodes(schemaVars);
        List<PvVar> asPvVars = schemaVars.stream()
                .filter(v -> v != null && !v.getIsDeleted())
                .map(PvVar::new)
                .toList();
        return completeAndProcessSchema(request, contractCode, messages, knownVarCodes, asPvVars, user);
    }

    @Override
    public LlmAssistResponse assistRefdict(LlmRefDictAssistRequest request, AuthenticatedUser user) {
        validateRefdictRequest(request);
        List<RefDictDto> dicts = refDictAdminService.listDicts(user.getTenantId());
        if (dicts == null) {
            dicts = List.of();
        }
        String existingRefdictsText = varsContextFormatter.formatRefdictsWithNames(dicts);

        String selectedDictCode = request.getSelectedDictCode() != null
                ? request.getSelectedDictCode().trim()
                : "";
        String selectedItemsText = "";
        if (!selectedDictCode.isBlank()) {
            List<RefDataItemDto> items = refDictAdminService.listData(user.getTenantId(), selectedDictCode);
            selectedItemsText = varsContextFormatter.formatRefdictItems(items);
        }

        List<LlmMessage> messages = promptAssembler.assembleForRefdict(
                request.getUserMessage().trim(),
                existingRefdictsText,
                selectedDictCode.isBlank() ? null : selectedDictCode,
                selectedItemsText);

        return completeAndProcessRefdict(request, messages, user);
    }

    @Override
    public LlmCalculatorAssistResponse assistCalculator(LlmCalculatorAssistRequest request, AuthenticatedUser user) {
        validateCalculatorRequest(request);
        CalculatorModel calculator = request.getCurrentCalculator();
        String userMessage = resolveCalculatorUserMessage(request);

        ProductVersionModel product = productService.getVersion(
                user.getTenantId(),
                calculator.getProductId(),
                calculator.getVersionNo());

        List<LlmMessage> messages = promptAssembler.assembleCalculator(userMessage, calculator);

        Set<String> knownVarCodes = calculator.getVars() == null
                ? Set.of()
                : calculator.getVars().stream()
                        .filter(Objects::nonNull)
                        .map(v -> v.getVarCode())
                        .filter(code -> code != null && !code.isBlank())
                        .collect(Collectors.toSet());
        LlmAssistRequest logRequest = toAssistRequest(request, userMessage);

        LlmAssistResponse llmResponse = completeAndProcess(
                logRequest,
                product,
                messages,
                knownVarCodes,
                user);

        LlmCalculatorAssistResponse response = new LlmCalculatorAssistResponse();
        response.setSuccess(llmResponse.isSuccess());

        if (llmResponse.isSuccess()) {
            if (!(llmResponse.getResult() instanceof CalculatorModel fromLlm)) {
                response.setSuccess(false);
                response.setMessage("В ответе нет данных калькулятора");
                return response;
            }

            calculatorApplicator.apply(calculator, fromLlm);
            response.setCalculator(calculator);
        } else if (llmResponse.getErrors() != null && !llmResponse.getErrors().isEmpty()) {
            response.setMessage(String.join("; ", llmResponse.getErrors()));
        } else {
            response.setMessage("LLM вернул ошибку");
        }

        return response;
    }

    private LlmAssistResponse completeAndProcess(
            LlmAssistRequest request,
            ProductVersionModel product,
            List<LlmMessage> messages,
            Set<String> knownVarCodes,
            AuthenticatedUser user) {
        TenantLlmRuntimeConfig tenantConfig = tenantLlmConfigService.resolve(user.getTenantId());
        String providerCode = resolveProviderCode(request, tenantConfig);
        int maxTokens = request.getTaskType() == LlmTaskType.CALCULATOR
                ? CALCULATOR_MAX_TOKENS
                : DEFAULT_MAX_TOKENS;
        LlmCompletionResult completion;
        try {
            completion = llmGateway.complete(
                    new LlmCompletionRequest(messages, null, 0.1, maxTokens, true),
                    tenantConfig,
                    request.getProviderCode(),
                    request.getModel());
        } catch (RuntimeException ex) {
            exchangeLogService.logFailure(request, product, messages, providerCode, user, ex.getMessage());
            throw ex;
        }

        LlmAssistResponse response = new LlmAssistResponse();
        response.setTaskType(request.getTaskType());
        response.setRawContent(completion.content());

        LlmUsage usage = new LlmUsage();
        usage.setProvider(providerCode);
        usage.setModel(completion.model());
        usage.setPromptTokens(completion.promptTokens());
        usage.setCompletionTokens(completion.completionTokens());
        usage.setLatencyMs(completion.latencyMs());
        response.setUsage(usage);

        if (completion.truncated()) {
            response.setSuccess(false);
            response.setErrors(List.of(TRUNCATION_ERROR));
            exchangeLogService.logExchange(request, product, messages, response, completion, providerCode, user);
            return response;
        }

        LlmResponseProcessor processor = processorRegistry.get(request.getTaskType());
        LlmProcessedResult processed = processor.process(
                completion.content(),
                knownVarCodes,
                product.getVars());

        response.setSuccess(processed.isSuccess());
        response.setResult(processed.getResult());
        response.setWarnings(processed.getWarnings());
        response.setErrors(enrichParseErrorsIfTruncated(processed.getErrors(), completion, maxTokens));

        exchangeLogService.logExchange(request, product, messages, response, completion, providerCode, user);
        return response;
    }

    private static List<String> enrichParseErrorsIfTruncated(
            List<String> errors,
            LlmCompletionResult completion,
            int maxTokens) {
        if (errors == null || errors.isEmpty()) {
            return errors;
        }
        boolean likelyTruncated = completion.completionTokens() >= maxTokens
                || errors.stream().anyMatch(e -> e != null && e.contains("Unexpected end-of-input"));
        if (!likelyTruncated) {
            return errors;
        }
        List<String> enriched = new ArrayList<>(errors);
        enriched.add(0, TRUNCATION_ERROR);
        return enriched;
    }

    private LlmAssistResponse completeAndProcessLob(
            LlmLobAssistRequest request,
            LobModel lob,
            List<LlmMessage> messages,
            Set<String> knownVarCodes,
            List<PvVar> vars,
            AuthenticatedUser user) {
        TenantLlmRuntimeConfig tenantConfig = tenantLlmConfigService.resolve(user.getTenantId());
        String providerCode = resolveLobProviderCode(request, tenantConfig);
        LlmCompletionResult completion;
        try {
            completion = llmGateway.complete(
                    new LlmCompletionRequest(messages, null, 0.1, 4096, true),
                    tenantConfig,
                    request.getProviderCode(),
                    request.getModel());
        } catch (RuntimeException ex) {
            exchangeLogService.logLobFailure(request, lob, messages, providerCode, user, ex.getMessage());
            throw ex;
        }

        LlmResponseProcessor processor = processorRegistry.get(request.getTaskType());
        LlmProcessedResult processed = processor.process(
                completion.content(),
                knownVarCodes,
                vars);

        LlmAssistResponse response = new LlmAssistResponse();
        response.setTaskType(request.getTaskType());
        response.setRawContent(completion.content());
        response.setSuccess(processed.isSuccess());
        response.setResult(processed.getResult());
        response.setWarnings(processed.getWarnings());
        response.setErrors(processed.getErrors());

        LlmUsage usage = new LlmUsage();
        usage.setProvider(providerCode);
        usage.setModel(completion.model());
        usage.setPromptTokens(completion.promptTokens());
        usage.setCompletionTokens(completion.completionTokens());
        usage.setLatencyMs(completion.latencyMs());
        response.setUsage(usage);

        exchangeLogService.logLobExchange(request, lob, messages, response, completion, providerCode, user);
        return response;
    }

    private LlmAssistResponse completeAndProcessSchema(
            LlmSchemaAssistRequest request,
            String contractCode,
            List<LlmMessage> messages,
            Set<String> knownVarCodes,
            List<PvVar> schemaAsPvVars,
            AuthenticatedUser user) {
        TenantLlmRuntimeConfig tenantConfig = tenantLlmConfigService.resolve(user.getTenantId());
        String providerCode = resolveSchemaProviderCode(request, tenantConfig);
        LlmCompletionResult completion;
        try {
            completion = llmGateway.complete(
                    new LlmCompletionRequest(messages, null, 0.1, 4096, true),
                    tenantConfig,
                    request.getProviderCode(),
                    request.getModel());
        } catch (RuntimeException ex) {
            exchangeLogService.logSchemaFailure(request, contractCode, messages, providerCode, user, ex.getMessage());
            throw ex;
        }

        LlmResponseProcessor processor = processorRegistry.get(LlmTaskType.SCHEMA);
        LlmProcessedResult processed = processor.process(
                completion.content(),
                knownVarCodes,
                schemaAsPvVars);

        LlmAssistResponse response = new LlmAssistResponse();
        response.setTaskType(LlmTaskType.SCHEMA);
        response.setRawContent(completion.content());
        response.setSuccess(processed.isSuccess());
        response.setResult(processed.getResult());
        response.setWarnings(processed.getWarnings());
        response.setErrors(processed.getErrors());

        LlmUsage usage = new LlmUsage();
        usage.setProvider(providerCode);
        usage.setModel(completion.model());
        usage.setPromptTokens(completion.promptTokens());
        usage.setCompletionTokens(completion.completionTokens());
        usage.setLatencyMs(completion.latencyMs());
        response.setUsage(usage);

        exchangeLogService.logSchemaExchange(
                request, contractCode, messages, response, completion, providerCode, user);
        return response;
    }

    private LlmAssistResponse completeAndProcessRefdict(
            LlmRefDictAssistRequest request,
            List<LlmMessage> messages,
            AuthenticatedUser user) {
        TenantLlmRuntimeConfig tenantConfig = tenantLlmConfigService.resolve(user.getTenantId());
        String providerCode = resolveRefdictProviderCode(request, tenantConfig);
        LlmCompletionResult completion;
        try {
            completion = llmGateway.complete(
                    new LlmCompletionRequest(messages, null, 0.1, 4096, true),
                    tenantConfig,
                    request.getProviderCode(),
                    request.getModel());
        } catch (RuntimeException ex) {
            exchangeLogService.logRefdictFailure(request, messages, providerCode, user, ex.getMessage());
            throw ex;
        }

        LlmResponseProcessor processor = processorRegistry.get(LlmTaskType.REFDICT);
        LlmProcessedResult processed = processor.process(completion.content(), Set.of(), List.of());

        LlmAssistResponse response = new LlmAssistResponse();
        response.setTaskType(LlmTaskType.REFDICT);
        response.setRawContent(completion.content());
        response.setSuccess(processed.isSuccess());
        response.setResult(processed.getResult());
        response.setWarnings(processed.getWarnings());
        response.setErrors(processed.getErrors());

        LlmUsage usage = new LlmUsage();
        usage.setProvider(providerCode);
        usage.setModel(completion.model());
        usage.setPromptTokens(completion.promptTokens());
        usage.setCompletionTokens(completion.completionTokens());
        usage.setLatencyMs(completion.latencyMs());
        response.setUsage(usage);

        exchangeLogService.logRefdictExchange(request, messages, response, completion, providerCode, user);
        return response;
    }

    private List<PvVar> lobVarsToPvVars(LobModel lob) {
        if (lob.getMpVars() == null || lob.getMpVars().isEmpty()) {
            return List.of();
        }
        return lob.getMpVars().stream()
                .filter(v -> v != null && !v.getIsDeleted())
                .map(PvVar::new)
                .toList();
    }

    private LlmAssistRequest toAssistRequest(LlmCalculatorAssistRequest request, String userMessage) {
        CalculatorModel calculator = request.getCurrentCalculator();
        LlmAssistRequest assistRequest = new LlmAssistRequest();
        assistRequest.setTaskType(request.getTaskType() != null ? request.getTaskType() : LlmTaskType.CALCULATOR);
        assistRequest.setUserMessage(userMessage);
        assistRequest.setProductId(firstNonNull(request.getProductId(), calculator.getProductId()));
        assistRequest.setVersionNo(firstNonNull(request.getVersionNo(), calculator.getVersionNo()));
        assistRequest.setPackageNo(firstNonBlank(request.getPackageNo(), calculator.getPackageNo()));
        assistRequest.setProviderCode(request.getProviderCode());
        assistRequest.setModel(request.getModel());
        return assistRequest;
    }

    private String resolveCalculatorUserMessage(LlmCalculatorAssistRequest request) {
        if (request.getUserMessage() != null && !request.getUserMessage().isBlank()) {
            return request.getUserMessage().trim();
        }
        CalculatorModel calculator = request.getCurrentCalculator();
        if (calculator != null && calculator.getLlmText() != null && !calculator.getLlmText().isBlank()) {
            return calculator.getLlmText().trim();
        }
        throw new BadRequestException("userMessage is required");
    }

    private static Long firstNonNull(Long primary, Long fallback) {
        return primary != null ? primary : fallback;
    }

    private static String firstNonBlank(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary;
        }
        return fallback;
    }

    private String resolveProviderCode(LlmAssistRequest request, TenantLlmRuntimeConfig tenantConfig) {
        if (request.getProviderCode() != null && !request.getProviderCode().isBlank()) {
            return request.getProviderCode();
        }
        return tenantConfig.getDefaultProvider();
    }

    private String resolveLobProviderCode(LlmLobAssistRequest request, TenantLlmRuntimeConfig tenantConfig) {
        if (request.getProviderCode() != null && !request.getProviderCode().isBlank()) {
            return request.getProviderCode();
        }
        return tenantConfig.getDefaultProvider();
    }

    private String resolveSchemaProviderCode(LlmSchemaAssistRequest request, TenantLlmRuntimeConfig tenantConfig) {
        if (request.getProviderCode() != null && !request.getProviderCode().isBlank()) {
            return request.getProviderCode();
        }
        return tenantConfig.getDefaultProvider();
    }

    private String resolveRefdictProviderCode(LlmRefDictAssistRequest request, TenantLlmRuntimeConfig tenantConfig) {
        if (request.getProviderCode() != null && !request.getProviderCode().isBlank()) {
            return request.getProviderCode();
        }
        return tenantConfig.getDefaultProvider();
    }

    private void validateRequest(LlmAssistRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (request.getTaskType() == null) {
            throw new BadRequestException("taskType is required");
        }
        if (request.getTaskType() != LlmTaskType.RULE && request.getTaskType() != LlmTaskType.PACKAGE) {
            throw new BadRequestException("Only RULE or PACKAGE taskType is supported for product assist");
        }
        if (request.getUserMessage() == null || request.getUserMessage().isBlank()) {
            throw new BadRequestException("userMessage is required");
        }
        if (request.getProductId() == null) {
            throw new BadRequestException("productId is required");
        }
        if (request.getVersionNo() == null) {
            throw new BadRequestException("versionNo is required");
        }
    }

    private void validateLobRequest(LlmLobAssistRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (request.getTaskType() == null) {
            throw new BadRequestException("taskType is required");
        }
        if (request.getTaskType() != LlmTaskType.RULE && request.getTaskType() != LlmTaskType.COVER) {
            throw new BadRequestException("Only RULE or COVER taskType is supported for LOB assist");
        }
        if (request.getUserMessage() == null || request.getUserMessage().isBlank()) {
            throw new BadRequestException("userMessage is required");
        }
        if (request.getLobCode() == null || request.getLobCode().isBlank()) {
            throw new BadRequestException("lobCode is required");
        }
    }

    private void validateSchemaRequest(LlmSchemaAssistRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (request.getTaskType() != null && request.getTaskType() != LlmTaskType.SCHEMA) {
            throw new BadRequestException("Only SCHEMA taskType is supported for schema assist");
        }
        if (request.getUserMessage() == null || request.getUserMessage().isBlank()) {
            throw new BadRequestException("userMessage is required");
        }
        if (request.getContractCode() == null || request.getContractCode().isBlank()) {
            throw new BadRequestException("contractCode is required");
        }
    }

    private void validateRefdictRequest(LlmRefDictAssistRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (request.getTaskType() != null && request.getTaskType() != LlmTaskType.REFDICT) {
            throw new BadRequestException("Only REFDICT taskType is supported for refdict assist");
        }
        if (request.getUserMessage() == null || request.getUserMessage().isBlank()) {
            throw new BadRequestException("userMessage is required");
        }
    }

    private void validateCalculatorRequest(LlmCalculatorAssistRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required");
        }
        if (request.getCurrentCalculator() == null) {
            throw new BadRequestException("currentCalculator is required");
        }
        CalculatorModel calculator = request.getCurrentCalculator();
        if (firstNonNull(request.getProductId(), calculator.getProductId()) == null) {
            throw new BadRequestException("productId is required");
        }
        if (firstNonNull(request.getVersionNo(), calculator.getVersionNo()) == null) {
            throw new BadRequestException("versionNo is required");
        }
        if (firstNonBlank(request.getPackageNo(), calculator.getPackageNo()) == null
                || firstNonBlank(request.getPackageNo(), calculator.getPackageNo()).isBlank()) {
            throw new BadRequestException("packageNo is required");
        }
        String userMessage = request.getUserMessage();
        String llmText = calculator.getLlmText();
        boolean hasMessage = userMessage != null && !userMessage.isBlank();
        boolean hasLlmText = llmText != null && !llmText.isBlank();
        if (!hasMessage && !hasLlmText) {
            throw new BadRequestException("userMessage is required");
        }
    }
}
