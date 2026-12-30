package ru.pt.calculator.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import lombok.RequiredArgsConstructor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.pt.api.dto.calculator.CalcVarKind;
import ru.pt.api.dto.calculator.CalculatorIntegrity;
import ru.pt.api.dto.calculator.TariffArrayStringRules;
import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.calculator.CalculatorTemplate;
import ru.pt.api.dto.calculator.CalculatorVar;
import ru.pt.api.dto.calculator.CalculatorVarMigration;
import ru.pt.api.dto.calculator.CoefficientDef;
import ru.pt.api.dto.calculator.FormulaDef;
import ru.pt.api.dto.calculator.FormulaLine;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvCover;
import ru.pt.api.dto.product.PvDeductible;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.ForbiddenException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.errors.ErrorConstants;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.auth.AuthZ.Action;
import ru.pt.api.service.auth.AuthZ.ResourceType;
import ru.pt.api.service.calculator.CalculatorService;
import ru.pt.api.service.calculator.CoefficientService;
import ru.pt.api.service.product.ProductServiceCRUD;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.calculator.entity.CalculatorEntity;
import ru.pt.calculator.entity.LobCalculatorTemplateEntity;
import ru.pt.calculator.repository.CalculatorRepository;
import ru.pt.calculator.repository.LobCalculatorTemplateRepository;
import ru.pt.calculator.utils.ValidatorImpl;
import ru.pt.domain.model.PvVarDefinition;
import ru.pt.domain.model.CalculatorContext;


import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static java.math.RoundingMode.HALF_UP;

@Service
@RequiredArgsConstructor
public class CalculatorServiceImpl implements CalculatorService {

    private static final Logger logger = LoggerFactory.getLogger(CalculatorServiceImpl.class);

    private final CalculatorRepository calculatorRepository;
    private final LobCalculatorTemplateRepository lobCalculatorTemplateRepository;
    private final CoefficientService coefficientService;
    private final ProductServiceCRUD productServiceCRUD;
    private final ObjectMapper objectMapper;
    private final SecurityContextHelper securityContextHelper;
    private final AuthorizationService authService;
    /**
     * Get current authenticated user from security context
     * @return AuthenticatedUser representing the current user
     * @throws ru.pt.api.dto.exception.BadRequestException if user is not authenticated
     */
    protected AuthenticatedUser getCurrentUser() {
        return securityContextHelper.getAuthenticatedUser()
                .orElseThrow(() -> new BadRequestException("Unable to get current user from context"));
    }

    /**
     * Get current tenant ID from authenticated user
     * @return Long representing the current tenant ID
     * @throws ru.pt.api.dto.exception.BadRequestException if user is not authenticated
     */
    protected Long getCurrentTenantId() {
        return getCurrentUser().getTenantId();
    }

    @Override
    @Transactional(readOnly = true)
    public CalculatorModel getCalculator(Long tenantId,Long productId, Long versionNo, String packageNo) {
        logger.debug("Getting calculator: productId={}, versionNo={}, packageNo={}", productId, versionNo, packageNo);
        
        authService.check(
                getCurrentUser(),
                ResourceType.PRODUCT,
                String.valueOf(productId),
                tenantId,
                Action.VIEW);

        Optional<CalculatorEntity> found =
                calculatorRepository.findByKeys(tenantId, productId, versionNo, packageNo);
        if (found.isEmpty()) {
            return null;
        }

        CalculatorEntity entity = found.get();
        String json = entity.getCalculator();
        
        try {
            logger.trace("Parsing calculator JSON for productId={}", productId);
            CalculatorModel model = readCalculatorModel(json);
            model.setId(entity.getId());
            model.setProductId(entity.getProductId());
            model.setProductCode(entity.getProductCode());
            model.setVersionNo(entity.getVersionNo());
            model.setPackageNo(entity.getPackageNo());

            normalizeCalculatorVars(tenantId, model, productId, versionNo, packageNo);
            return model;

        } catch (JsonProcessingException e) {
            logger.error("Failed to parse calculator JSON: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    @Transactional(readOnly = true)
    @Override
    public CalculatorModel getCalculatorById(Long tenantId, Long calculatorId) {
        
        logger.debug("Getting calculator by ID: tenantId={}, calculatorId={}", tenantId, calculatorId);
        Optional<CalculatorEntity> opt = calculatorRepository.findById(calculatorId);
        if (opt.isEmpty()) {
            return null;
        }
        CalculatorEntity entity = opt.get();

        return getCalculator(tenantId, entity.getProductId(), entity.getVersionNo(), entity.getPackageNo());       
    }

    private CalculatorEntity createCalculatorEntity(Long tenantId, Long productId, String productCode,Long versionNo, String packageNo) {
        ProductVersionModel productVersionModel = productServiceCRUD.getVersion(tenantId, productId, versionNo);

        // create empty calculator JSON as per spec
        CalculatorModel calculatorModel = new CalculatorModel();
        calculatorModel.setProductId(productId);
        calculatorModel.setProductCode(productCode);
        calculatorModel.setVersionNo(versionNo);
        calculatorModel.setPackageNo(packageNo);
        calculatorModel.setVars(new ArrayList<>());
        calculatorModel.setFormulas(new ArrayList<>());
        calculatorModel.setCoefficients(new ArrayList<>());

        FormulaDef formulaDef = new FormulaDef();
        formulaDef.setVarCode("pkg" + packageNo + "_formula");
        formulaDef.setVarName("Calculator for package:" + packageNo);

        formulaDef.setLines(new ArrayList<>());
        calculatorModel.getFormulas().add(formulaDef);

        applyPackageCoverVars(calculatorModel, productVersionModel, packageNo);

        CalculatorEntity e = new CalculatorEntity();
        e.setTId(tenantId);
        e.setProductId(productId);
        e.setProductCode(productCode);
        e.setVersionNo(versionNo);
        e.setPackageNo(packageNo);
        try {
            e.setCalculator(objectMapper.writeValueAsString(calculatorModel));
        } catch (JsonProcessingException ex) {
            throw new RuntimeException(ex);
        }
        return e;
    }


    @Override
    @Transactional
    public CalculatorModel createCalculator(Long tenantId, Long productId, Long versionNo, String packageNo, Long templateId)
    {
        logger.info("Creating calculator if missing: tenantId={}, productId={}, productCode={}, versionNo={}, packageNo={}",
                tenantId, productId, versionNo, packageNo);
        ProductVersionModel productVersionModel = productServiceCRUD.getVersion(tenantId, productId, versionNo);

        Optional<CalculatorEntity> existingOpt = calculatorRepository.findByKeys(tenantId, productId, versionNo, packageNo);
        if (existingOpt.isPresent()) {
            logger.debug("Calculator already exists, returning existing");
            return getCalculator(tenantId, productId, versionNo, packageNo);
        }

        logger.info("Calculator not found, creating new one");
        CalculatorEntity e = createCalculatorEntity(tenantId, productId, productVersionModel.getCode(), versionNo, packageNo);
        CalculatorModel calculatorModel;

        if (templateId != null) {
            LobCalculatorTemplateEntity templateEntity = lobCalculatorTemplateRepository.findById(templateId)
                    .orElseThrow(() -> new NotFoundException("Template not found: " + templateId));
            try {
                calculatorModel = readCalculatorModel(templateEntity.getCalculatorJson());
                calculatorModel.setId(null);
                calculatorModel.setProductId(productId);
                calculatorModel.setProductCode(productVersionModel.getCode());
                calculatorModel.setVersionNo(versionNo);
                calculatorModel.setPackageNo(packageNo);
                
                e.setCalculator(objectMapper.writeValueAsString(calculatorModel));
            } catch (JsonProcessingException ex) {
                throw new RuntimeException("Failed to parse template calculator JSON", ex);
            }
        } else {
            try {
                calculatorModel = readCalculatorModel(e.getCalculator());
                
            } catch (JsonProcessingException ex) {
                throw new RuntimeException("Failed to parse default calculator JSON", ex);
            }
        }

        CalculatorEntity saved = calculatorRepository.save(e);
        calculatorModel.setId(saved.getId());

        normalizeCalculatorVars(tenantId, calculatorModel, productId, versionNo, packageNo);

        try {
            saved.setCalculator(objectMapper.writeValueAsString(calculatorModel));
        } catch (JsonProcessingException ex) {
            throw new RuntimeException(ex);
        }
        saved = calculatorRepository.save(saved);

        try {
            CalculatorModel model = readCalculatorModel(saved.getCalculator());
            logger.info("Calculator created successfully: id={}, productId={}", saved.getId(), productId);
            return model;
        } catch (JsonProcessingException ex) {
            logger.error("Failed to parse saved calculator JSON: {}", ex.getMessage(), ex);
            throw new RuntimeException(ex);
        } catch (Exception ex) {
            logger.error("Unexpected error creating calculator: {}", ex.getMessage(), ex);
            throw new RuntimeException(ex);
        }
    }

    @Override
    @Transactional
    public CalculatorModel updateCalculator(Long tenantId, Long productId, String productCode, Long versionNo,
                                             String packageNo, CalculatorModel newJson) {
        
        authService.check(
                getCurrentUser(),
                ResourceType.PRODUCT,
                String.valueOf(productId),
                tenantId,
                Action.MANAGE);
        CalculatorEntity entity = calculatorRepository.findByKeys(tenantId, productId, versionNo, packageNo)
                .orElseThrow(() -> new IllegalArgumentException("Calculator not found for productId=" + productId + ", versionNo=" + versionNo + ", packageNo=" + packageNo));

        newJson.setId(entity.getId());
        newJson.setProductId(productId);
        newJson.setProductCode(productCode);
        newJson.setVersionNo(versionNo);
        newJson.setPackageNo(packageNo);

        normalizeCalculatorVars(tenantId, newJson, productId, versionNo, packageNo);

        String calculatorJson;
        try {
            calculatorJson = objectMapper.writeValueAsString(newJson);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        entity.setCalculator(calculatorJson);

        CalculatorEntity saved = calculatorRepository.save(entity);
        String calculator = saved.getCalculator();
        try {
            return readCalculatorModel(calculator);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    @Transactional
    public void deleteCalculator(Long tenantId, Long productId, Long versionNo, String packageNo) {
        
        authService.check(
                getCurrentUser(),
                ResourceType.PRODUCT,
                String.valueOf(productId),
                tenantId,
                Action.MANAGE);
        logger.info("Deleting calculator: productId={}, versionNo={}, packageNo={}", productId, versionNo, packageNo);

        CalculatorModel calcModel = getCalculator(tenantId, productId, versionNo, packageNo);
        if (calcModel == null) {
            logger.warn("Calculator not found for productId=" + productId + ", versionNo=" + versionNo + ", packageNo=" + packageNo);
            return;
        }

        Long calculatorId = calcModel.getId();
        if (calculatorId != null && calcModel.getCoefficients() != null) {
            
            for (CoefficientDef coefficient : calcModel.getCoefficients()) {
                if (coefficient == null || coefficient.getVarCode() == null) {
                    continue;
                }
                coefficientService.replaceTable( calculatorId, coefficient.getVarCode(), List.of());
            }
        }

        CalculatorEntity entity = calculatorRepository.findByKeys(tenantId, productId, versionNo, packageNo)
                .orElse(null);
        if (entity == null) {
            logger.info("Calculator not found, nothing to delete: productId={}, versionNo={}, packageNo={}",
                    productId, versionNo, packageNo);
            return;
        }
        calculatorRepository.delete(entity);
        logger.info("Calculator deleted: id={}", entity.getId());
    }

    @Transactional
    public CalculatorModel saveCalculator(Long tenantId, CalculatorModel calculator, boolean isUpdate) {
        

        Long id = calculator.getId();
        Long productId = calculator.getProductId();
        String productCode = calculator.getProductCode();
        Long versionNo = calculator.getVersionNo();
        String packageNo = calculator.getPackageNo();

        CalculatorModel calcExists = getCalculator(tenantId, productId, versionNo, packageNo); 
        if (calcExists != null) {
            if (!isUpdate) {
                throw new BadRequestException(
                        "Calculator already exists: productId=" + productId
                                + ", versionNo=" + versionNo + ", packageNo=" + packageNo);
            } else {
                id = calcExists.getId();
            }
        }

        CalculatorEntity e = new CalculatorEntity();
        e.setId(id);
        e.setTId(tenantId);
        e.setProductId(productId);
        e.setProductCode(productCode);
        e.setVersionNo(versionNo);
        e.setPackageNo(packageNo);
        e.setCalculator("{}");
        CalculatorEntity saved = calculatorRepository.save(e);

        calculator.setId(saved.getId());
        normalizeCalculatorVars(tenantId, calculator, productId, versionNo, packageNo);
        String calculatorJson;
        try {
            calculatorJson = objectMapper.writeValueAsString(calculator);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        saved.setCalculator(calculatorJson);
        saved = calculatorRepository.save(saved);

        String savedCalculatorJson = saved.getCalculator();

        try {
            return readCalculatorModel(savedCalculatorJson);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException(ex);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    @Transactional
    @Override
    public void copyCalculator(Long tenantId, Long productId, Long versionNo, String packageNo, Long versionNoTo) {
       
        logger.info("Copying calculator: productId={}, from version={} to version={}, packageNo={}", 
                productId, versionNo, versionNoTo, packageNo);

        if (Objects.equals(versionNo, versionNoTo)) {
            logger.warn("Source and target version are the same ({}), skipping copy", versionNo);
            return;
        }

        Optional<CalculatorEntity> sourceOpt =
                calculatorRepository.findByKeys(tenantId, productId, versionNo, packageNo);
        if (sourceOpt.isEmpty()) {
            logger.warn("Source calculator not found, skipping copy");
            return;
        }
        CalculatorModel calc;
        try {
            calc = readCalculatorModel(sourceOpt.get().getCalculator());
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        Long calcIdFrom = sourceOpt.get().getId();
        calc.setProductId(productId);
        calc.setProductCode(sourceOpt.get().getProductCode());
        calc.setPackageNo(packageNo);
        calc.setVersionNo(versionNoTo);
        calc.setId(null);

        boolean targetExists = calculatorRepository
                .findByKeys(tenantId, productId, versionNoTo, packageNo)
                .isPresent();
        CalculatorModel newCalc = saveCalculator(tenantId, calc, targetExists);
        logger.info("Calculator copied successfully to version {}", versionNoTo);

        if (calcIdFrom == null || newCalc.getId() == null) {
            return;
        }
        //int from = Math.toIntExact(calcIdFrom);
        //int to = Math.toIntExact(newCalc.getId());
        for (CoefficientDef coefficient : newCalc.getCoefficients()) {
            if (coefficient == null || coefficient.getVarCode() == null) {
                continue;
            }
            coefficientService.copyCoefficient(calcIdFrom, newCalc.getId(), coefficient.getVarCode());
        }
    }


/*********************************/    
    @Override
    @Transactional
    public CalculatorTemplate createTemplate(Long tenantId, String lobCode, Long calculatorId) {
        if (lobCode == null || lobCode.isBlank()) {
            throw new BadRequestException("lobCode is required");
        }
        if (calculatorId == null) {
            throw new BadRequestException("calculatorId is required");
        }

        authService.check(
                getCurrentUser(),
                ResourceType.LOB,
                lobCode,
                tenantId,
                Action.MANAGE);

        CalculatorEntity calculatorEntity = calculatorRepository.findById(calculatorId)
                .orElseThrow(() -> new NotFoundException("Calculator not found: " + calculatorId));
        if (!tenantId.equals(calculatorEntity.getTId())) {
            throw new ForbiddenException("Calculator does not belong to tenant");
        }

        CalculatorModel model;
        try {
            model = readCalculatorModel(calculatorEntity.getCalculator());
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Calculator JSON is invalid");
        }

        FormulaDef firstFormula = model.getFormulas() == null || model.getFormulas().isEmpty()
                ? null
                : model.getFormulas().getFirst();

        stripTemplateProductFields(model);

        LobCalculatorTemplateEntity templateEntity = new LobCalculatorTemplateEntity();
        templateEntity.setTId(tenantId);
        templateEntity.setLobCode(lobCode);
        templateEntity.setCalculatorId(calculatorId);
        templateEntity.setCalculatorName(
                firstFormula != null && firstFormula.getVarName() != null && !firstFormula.getVarName().isBlank()
                        ? firstFormula.getVarName()
                        : "calculator-" + calculatorId
        );
        templateEntity.setCalculatorFormulaJson("[]");
        try {
            templateEntity.setCalculatorJson(writeTemplateCalculatorJson(model));
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Failed to serialize calculator template");
        }
        LobCalculatorTemplateEntity saved = lobCalculatorTemplateRepository.save(templateEntity);
        return new CalculatorTemplate(
                saved.getId(),
                saved.getCalculatorName(),
                model
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<CalculatorTemplate> getTemplates(Long tenantId, String lobCode) {
        if (lobCode == null || lobCode.isBlank()) {
            throw new BadRequestException("lobCode is required");
        }

        authService.check(
                getCurrentUser(),
                ResourceType.LOB,
                lobCode,
                tenantId,
                Action.VIEW);

        List<LobCalculatorTemplateEntity> templates = lobCalculatorTemplateRepository
                .findByTIdAndLobCodeOrderByIdDesc(tenantId, lobCode);

        List<CalculatorTemplate> result = new ArrayList<>();

        
        for (LobCalculatorTemplateEntity template : templates) {
            CalculatorModel calculator = readTemplateCalculator(template);
            if (calculator == null) {
                continue;
            }
            result.add(new CalculatorTemplate(
                    template.getId(),
                    template.getCalculatorName(),
                    calculator
            ));
        }
        return result;
    }

    @Override
    @Transactional
    public CalculatorTemplate updateTemplateName(Long tenantId, Long templateId, String templateName) {
        if (templateId == null) {
            throw new BadRequestException("templateId is required");
        }
        if (templateName == null || templateName.isBlank()) {
            throw new BadRequestException("templateName is required");
        }

        LobCalculatorTemplateEntity template = lobCalculatorTemplateRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("Template not found: " + templateId));
        if (!tenantId.equals(template.getTId())) {
            throw new ForbiddenException("Template does not belong to tenant");
        }

        authService.check(
                getCurrentUser(),
                ResourceType.LOB,
                template.getLobCode(),
                tenantId,
                Action.MANAGE);

        template.setCalculatorName(templateName.trim());
        LobCalculatorTemplateEntity saved = lobCalculatorTemplateRepository.save(template);
        return new CalculatorTemplate(saved.getId(), saved.getCalculatorName(), readTemplateCalculator(saved));
    }

    private CalculatorModel readTemplateCalculator(LobCalculatorTemplateEntity template) {
        try {
            CalculatorModel calculator = readCalculatorModel(
                    template.getCalculatorJson() != null ? template.getCalculatorJson() : "{}");
            stripTemplateProductFields(calculator);
            return calculator;
        } catch (JsonProcessingException e) {
            logger.warn("Skipping broken template id={}: {}", template.getId(), e.getMessage());
            return null;
        }
    }

    @Override
    @Transactional
    public void deleteTemplate(Long tenantId, Long templateId) {
        if (templateId == null) {
            throw new BadRequestException("templateId is required");
        }

        LobCalculatorTemplateEntity template = lobCalculatorTemplateRepository.findById(templateId)
                .orElseThrow(() -> new NotFoundException("Template not found: " + templateId));
        if (!tenantId.equals(template.getTId())) {
            throw new ForbiddenException("Template does not belong to tenant");
        }

        authService.check(
                getCurrentUser(),
                ResourceType.LOB,
                template.getLobCode(),
                tenantId,
                Action.MANAGE);

        lobCalculatorTemplateRepository.delete(template);
    }

    private CalculatorModel readCalculatorModel(String json) throws JsonProcessingException {
        CalculatorModel model = objectMapper.readValue(json, CalculatorModel.class);
        CalculatorVarMigration.normalizeModel(model);
        return model;
    }

    private void stripTemplateProductFields(CalculatorModel model) {
        if (model == null) {
            return;
        }
        model.setId(null);
        model.setProductId(null);
        model.setProductCode(null);
        model.setVersionNo(null);
        model.setPackageNo(null);
        model.setLlmText(null);
    }

    private String writeTemplateCalculatorJson(CalculatorModel model) throws JsonProcessingException {
        ObjectNode node = objectMapper.valueToTree(model);
        node.remove("id");
        node.remove("productId");
        node.remove("productCode");
        node.remove("versionNo");
        node.remove("packageNo");
        node.remove("llmText");
        return objectMapper.writeValueAsString(node);
    }

    @Override
    @Transactional
    public void syncCoverVars(Long tenantId, Long calculatorId, PvCover cover) {
        if (calculatorId == null || cover == null || cover.getCode() == null || cover.getCode().isBlank()) {
            return;
        }
        updateCalculatorVars(tenantId, calculatorId, model -> {
            removeCoverVarsFromModel(model, cover.getCode());
            addCoverVarsByMode(model, cover);
        });
    }

    @Override
    @Transactional
    public void removeCoverVars(Long tenantId, Long calculatorId, String coverCode) {
        if (calculatorId == null || coverCode == null || coverCode.isBlank()) {
            return;
        }
        updateCalculatorVars(tenantId, calculatorId, model -> removeCoverVarsFromModel(model, coverCode));
    }

    /** При создании калькулятора заполнить vars покрытий пакета по режимам. */
    private void applyPackageCoverVars(CalculatorModel model, ProductVersionModel productVersionModel, String packageNo) {
        if (model.getVars() == null) {
            model.setVars(new ArrayList<>());
        }
        if (productVersionModel == null || productVersionModel.getPackages() == null) {
            return;
        }
        productVersionModel.getPackages().stream()
                .filter(pkg -> Objects.equals(pkg.getCode(), packageNo))
                .findFirst()
                .ifPresent(pkg -> {
                    if (pkg.getCovers() == null) {
                        return;
                    }
                    for (PvCover cover : pkg.getCovers()) {
                        if (cover == null || cover.getCode() == null || cover.getCode().isBlank()) {
                            continue;
                        }
                        removeCoverVarsFromModel(model, cover.getCode());
                        addCoverVarsByMode(model, cover);
                    }
                });
    }

    private void updateCalculatorVars(Long tenantId, Long calculatorId, java.util.function.Consumer<CalculatorModel> mutation) {
        CalculatorEntity entity = calculatorRepository.findById(calculatorId).orElse(null);
        if (entity == null || !tenantId.equals(entity.getTId())) {
            logger.warn("Calculator not found for cover var sync: calculatorId={}", calculatorId);
            return;
        }
        try {
            CalculatorModel model = readCalculatorModel(entity.getCalculator());
            if (model.getVars() == null) {
                model.setVars(new ArrayList<>());
            }
            mutation.accept(model);
            normalizeCalculatorVars(tenantId, model, entity.getProductId(), entity.getVersionNo(), entity.getPackageNo());
            entity.setCalculator(objectMapper.writeValueAsString(model));
            calculatorRepository.save(entity);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private static void removeCoverVarsFromModel(CalculatorModel model, String coverCode) {
        String prefix = "co_" + coverCode + "_";
        model.getVars().removeIf(v -> v != null && v.getVarCode() != null && v.getVarCode().startsWith(prefix));
    }

    private static void addCoverVarsByMode(CalculatorModel model, PvCover cover) {
        String code = cover.getCode();
        String name = cover.getName() != null ? cover.getName() : "";
        if ("CALCULATED".equals(normalizeMode(cover.getPremiumMode()))) {
            model.getVars().add(coverVar("co_" + code + "_premium", "Премия по покрытия " + name, null));
        }
        if ("CALCULATED".equals(normalizeMode(cover.getSumInsuredMode()))) {
            model.getVars().add(coverVar("co_" + code + "_sumInsured", "Страховая сумма по покрытия " + name, null));
        }
        if (!"NONE".equals(normalizeMode(cover.getDeductibleMode()))) {
            model.getVars().add(coverVar("co_" + code + "_deductible", "Франшиза по покрытия " + name, null));
            if (cover.getDeductibles() != null) {
                for (PvDeductible deductible : cover.getDeductibles()) {
                    if (deductible == null || deductible.getId() == null) {
                        continue;
                    }
                    model.getVars().add(coverVar(
                            "co_" + code + "_deductible_" + deductible.getId(),
                            "Франшиза: " + name,
                            deductible.getId().toString()));
                }
            }
        }
    }

    private static CalculatorVar coverVar(String varCode, String varName, String varValue) {
        CalculatorVar v = new CalculatorVar(varCode, varName, CalcVarKind.COVER, VarDataType.NUMBER);
        v.setSystem(true);
        if (varValue != null) {
            v.setVarValue(varValue);
        }
        return v;
    }

    private static String normalizeMode(String mode) {
        if (mode == null || mode.isBlank()) {
            return "NONE";
        }
        return mode.trim().toUpperCase();
    }

    /**
     * Стандартный словарь калькулятора:
     * POLICY — заново из продукта {@code isTarifFactor=true};
     * COVER — заново из покрытий пакета;
     * COEFFICIENT — заново из списка coefficients;
     * CONST и VAR сохраняются.
     */
    private void normalizeCalculatorVars(
            Long tenantId,
            CalculatorModel model,
            Long productId,
            Long versionNo,
            String packageNo) {
        if (model == null) {
            return;
        }
        CalculatorVarMigration.normalizeModel(model);
        ProductVersionModel product = productServiceCRUD.getVersion(tenantId, productId, versionNo);
        rebuildPolicyVars(model, product);
        rebuildCoverVars(model, product, packageNo);
        CalculatorIntegrity.normalizeAndValidate(model);
        TariffArrayStringRules.requireCalculator(model.getCoefficients());
    }

    private void rebuildPolicyVars(CalculatorModel model, ProductVersionModel product) {
        if (model.getVars() == null) {
            model.setVars(new ArrayList<>());
        }
        model.getVars().removeIf(CalculatorServiceImpl::isPolicyVar);
        if (product == null || product.getVars() == null) {
            return;
        }
        Set<String> existing = model.getVars().stream()
                .filter(Objects::nonNull)
                .map(CalculatorVar::getVarCode)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        product.getVars().stream()
                .filter(Objects::nonNull)
                .filter(v -> v.getIsTarifFactor())
                .filter(v -> v.getVarCode() != null && !v.getVarCode().isBlank())
                .filter(v -> !v.getIsDeleted())
                .filter(v -> !existing.contains(v.getVarCode()))
                .forEach(v -> {
                    CalculatorVar policy = new CalculatorVar(
                            v.getVarCode(),
                            v.getVarName() != null ? v.getVarName() : v.getVarCode(),
                            CalcVarKind.POLICY,
                            v.getVarDataType() != null ? v.getVarDataType() : VarDataType.NUMBER);
                    model.getVars().add(policy);
                    existing.add(v.getVarCode());
                });
    }

    private void rebuildCoverVars(CalculatorModel model, ProductVersionModel product, String packageNo) {
        if (model.getVars() == null) {
            model.setVars(new ArrayList<>());
        }
        model.getVars().removeIf(CalculatorServiceImpl::isCoverVar);
        applyPackageCoverVars(model, product, packageNo);
    }

    private static boolean isPolicyVar(CalculatorVar var) {
        if (var == null) {
            return false;
        }
        if (var.getVarKind() == CalcVarKind.POLICY) {
            return true;
        }
        return CalcVarKind.parse(var.getVarType()) == CalcVarKind.POLICY;
    }

    private static boolean isCoverVar(CalculatorVar var) {
        if (var == null) {
            return false;
        }
        if (var.getVarKind() == CalcVarKind.COVER) {
            return true;
        }
        if (CalcVarKind.parse(var.getVarType()) == CalcVarKind.COVER) {
            return true;
        }
        return CalculatorVarMigration.isCoverCode(var.getVarCode());
    }

    @Override
    public void runCalculator(
        Long tenantId,
        Long productId,
        Long versionNo,
        String packageNo,
        CalculatorContext ctx
    ) {
        
        logger.info("Running calculator: productId={}, versionNo={}, packageNo={}", productId, versionNo, packageNo);

        CalculatorModel model = getCalculator(tenantId, productId, versionNo, packageNo);
        if (model == null || model.getFormulas() == null || model.getFormulas().isEmpty()) {
            logger.warn("Calculator not found or has no formulas, skipping");
            return;
        }

        // В контекст расчёта: calculator-local (CONST/COEFFICIENT/VAR) + POLICY (tarifFactor) + COVER.
        // POLICY/COVER — только если definition ещё нет (не затираем вход из продукта/оркестратора).
        if (model.getVars() != null) {
            for (CalculatorVar v : model.getVars()) {
                if (v == null || v.getVarKind() == null || v.getVarCode() == null) {
                    continue;
                }
                CalcVarKind varKind = v.getVarKind();
                switch (varKind) {
                    case CONST, COVER -> {
                        // COVER — константа из продукта (напр. co_*_deductibleNr_<id>); value как у CONST
                        ctx.putDefinition(PvVarDefinition.fromCalculatorVar(v));
                        if (v.getVarValue() != null && !v.getVarValue().isBlank()) {
                            ctx.put(v.getVarCode(), new BigDecimal(v.getVarValue()));
                        }
                    }
                    case COEFFICIENT, VAR -> ctx.putDefinition(PvVarDefinition.fromCalculatorVar(v));
                    case POLICY -> {
                        if (ctx.getDefinition(v.getVarCode()) == null) {
                            ctx.putDefinition(PvVarDefinition.fromCalculatorVar(v));
                        }
                    }
                    default -> {
                        // ignore
                    }
                }
            }
        }

        // Из продукта — только isTarifFactor=true (если ещё нет в контексте).
        ProductVersionModel product = productServiceCRUD.getVersion(tenantId, productId, versionNo);
        if (product != null && product.getVars() != null) {
            for (ru.pt.api.dto.product.PvVar pv : product.getVars()) {
                if (pv == null
                        || !pv.getIsTarifFactor()
                        || pv.getIsDeleted()
                        || pv.getVarCode() == null
                        || pv.getVarCode().isBlank()) {
                    continue;
                }
                if (ctx.getDefinition(pv.getVarCode()) == null) {
                    ctx.putDefinition(PvVarDefinition.fromPvVar(pv));
                }
            }
        }

        // Получить формулу калькулятора. Она у пакета одна
        FormulaDef formula = model.getFormulas().getFirst();
        logger.debug("Executing formula: {}", formula.getVarCode());

        List<FormulaLine> lines = new ArrayList<>(formula.getLines());
        lines.sort(Comparator.comparing(FormulaLine::getNr, Comparator.nullsLast(Long::compareTo)));
        logger.trace("Sorted {} formula lines", lines.size());

        for (FormulaLine line : lines) {
            logger.trace("Processing line {}: {} {} {}", line.getNr(), 
                    line.getExpressionLeft(), line.getExpressionOperator(), line.getExpressionRight());

        // ---------- CONDITION ----------
        if (line.hasCondition()) {
            boolean ok = ValidatorImpl.validate(
                ctx,
                line.getConditionLeft(),
                line.getConditionRight(),
                null,
                line.getConditionOperator()
            );
            logger.trace("Condition evaluated: {}", ok);
            if (!ok) continue;
        }

        // ---------- LEFT / RIGHT ----------
        BigDecimal left = resolveValue(ctx, model, line.getExpressionLeft());
        BigDecimal right = resolveValue(ctx, model, line.getExpressionRight());
        logger.trace("Resolved values: left={}, right={}", left, right);

        // ---------- COMPUTE ----------
        BigDecimal result = compute( left, line.getExpressionOperator(), right );

        String rslt = result != null ? result.toString() : "";
        String lft = left != null ? left.toString() : "";
        String rgt = right != null ? right.toString() : "";
        String opr = line.getExpressionOperator();

        logger.debug("Calculator operation: {} {} {} = {}", lft, opr, rgt, rslt);

        if (line.getPostProcessor() != null) {
            BigDecimal original = result;
            result = postProcess(result, line.getPostProcessor());
            logger.trace("Post-processed {} -> {} using {}", original, result, line.getPostProcessor());
        }

        // ---------- WRITE RESULT ----------
        if (line.getExpressionResult() != null && !line.getExpressionResult().isBlank()) {
            ctx.put(line.getExpressionResult(), result);
            logger.trace("Stored result: {}={}", line.getExpressionResult(), result);
        }
    }

    logger.info("Calculator execution completed");
}


    protected BigDecimal resolveValue(CalculatorContext ctx, CalculatorModel model, String varCode)
    {
        logger.trace("Resolving value for varCode: {}", varCode);
        PvVarDefinition varDef = ctx.getDefinition(varCode);
        if (varDef == null) {
            logger.trace("Variable definition not found for: {}", varCode);
            return null;
        }

        if (varDef.getSourceType() == PvVarDefinition.VarSourceType.COEFFICIENT) {
            logger.debug("Resolving coefficient: {}", varCode);
            CoefficientDef cd = model.getCoefficients().stream().filter(c -> c.getVarCode().equals(varCode)).findFirst().orElse(null);
            if (cd == null) {
                logger.warn("Coefficient definition not found for varCode: {}", varCode);
                return null;
            }
            Long calcId = model.getId();
            if (calcId == null) {
                logger.warn("Calculator model has no id; cannot resolve coefficient {}", varCode);
                return null;
            }
            String s = coefficientService.getCoefficientValue(
                    calcId, varCode, ctx, cd.getColumns(), cd.getResultAggregate());
            logger.debug("Coefficient value resolved: {}={}", varCode, s);
            
            // Если вернулся null — строка в таблице не найдена или не задана переменная условия.
            // Можно задать альтернативу (altVarValue / altVarCode) или errorTextIfNotFound.
            if (s == null) {
                if (cd.getAltVarValue() != null ) {
                    s = cd.getAltVarValue().toString();
                } else if (cd.getAltVarCode() != null && !cd.getAltVarCode().isBlank()) {
                    s = (ctx.getDecimal(cd.getAltVarCode())).toString();
                } else if (cd.getErrorTextIfNotFound() != null && !cd.getErrorTextIfNotFound().isBlank()) {
                    throw new BadRequestException(cd.getErrorTextIfNotFound());
                } else {
                    throw new BadRequestException(ErrorConstants.createErrorModel(
                            400,
                            ErrorConstants.coefficientNotFound(varCode),
                            ErrorConstants.DOMAIN_CALCULATOR,
                            ErrorConstants.REASON_NOT_FOUND,
                            varCode
                    ));
                }
            }
            try {
                ctx.put(varCode, new BigDecimal(s));
            } catch (Exception e) {
                logger.warn("Failed to parse coefficient value '{}' for {}, using ZERO", s, varCode);
                ctx.put(varCode, BigDecimal.ZERO);
            }
        
        }
        BigDecimal value = ctx.getDecimal(varCode);
        logger.trace("Resolved value: {}={}", varCode, value);
        return value;
    }

    private BigDecimal compute(BigDecimal left, String operator, BigDecimal right) {
        if (operator == null || operator.isBlank()) return left;

        switch (operator.trim()) {
            case "+":
                if (left != null && right != null) return left.add(right);
                if (left == null && right == null) return null;
                if (left == null) return right;
                return left;
            case "-":
                if (left != null && right != null) return left.subtract(right);
                if (left == null && right == null) return null;
                if (left == null) return right.negate();
                return left;
            case "*":
                if (left != null && right != null) return left.multiply(right);
                return null;
            case "/":
                if (left != null && right != null && right != BigDecimal.ZERO) return left.divide(right);
                return null;
            case "min":
                if (left == null && right == null) return null;
                if (left == null) return right;
                if (right == null) return left;
                return left.min(right);
            case "max":
                if (left == null && right == null) return null;
                if (left == null) return right;
                if (right == null) return left;
                return left.max(right);
            default:
                return left;
        }
    }

    private BigDecimal postProcess(BigDecimal value, String postProcessor) {
        if (value == null || postProcessor == null) return value;

        String pp = postProcessor.trim().toLowerCase();
        if (!pp.startsWith("round")) {
            return value;
        }

        // Extract scale (default is 2)
        int scale = 2;
        if ("round2".equals(pp)) {
            scale = 2;
        } else {
            String digits = pp.replaceAll("[^0-9]", "");
            if (!digits.isEmpty()) {
                try {
                    scale = Integer.parseInt(digits);
                } catch (Exception ignored) {
                    // Keep default scale = 2
                }
            }
        }

        // Determine rounding mode
        RoundingMode roundingMode = HALF_UP; // default
        if (pp.contains("_")) {
            String modePart = pp.substring(pp.lastIndexOf("_") + 1);
            switch (modePart) {
                case "up":
                    roundingMode = RoundingMode.UP;
                    break;
                case "down":
                    roundingMode = RoundingMode.DOWN;
                    break;
                case "ceiling":
                    roundingMode = RoundingMode.CEILING;
                    break;
                case "floor":
                    roundingMode = RoundingMode.FLOOR;
                    break;
                case "halfup":
                case "half_up":
                    roundingMode = RoundingMode.HALF_UP;
                    break;
                case "halfdown":
                case "half_down":
                    roundingMode = RoundingMode.HALF_DOWN;
                    break;
                case "halfeven":
                case "half_even":
                    roundingMode = RoundingMode.HALF_EVEN;
                    break;
                default:
                    roundingMode = HALF_UP;
                    break;
            }
        }

        return value.setScale(scale, roundingMode);
    }
}
