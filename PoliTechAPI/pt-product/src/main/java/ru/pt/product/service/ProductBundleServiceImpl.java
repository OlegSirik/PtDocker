package ru.pt.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.calculator.CoefficientDataRow;
import ru.pt.api.dto.calculator.CoefficientDef;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.InternalServerErrorException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.product.ProductBundle;
import ru.pt.api.dto.product.ProductBundleCalculator;
import ru.pt.api.dto.product.ProductBundleExamples;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.rules.RuleDto;
import ru.pt.api.dto.rules.RuleScopeType;
import ru.pt.api.dto.rules.RuleType;
import ru.pt.api.http.OptimisticLockHolder;
import ru.pt.api.service.calculator.CalculatorService;
import ru.pt.api.service.calculator.CoefficientService;
import ru.pt.api.service.product.ProductBundleService;
import ru.pt.api.service.product.ProductService;
import ru.pt.api.service.product.ProductTestService;
import ru.pt.api.service.rules.RuleManagementService;
import ru.pt.product.entity.ProductTestEntity;
import ru.pt.product.entity.ProductVersionEntity;
import ru.pt.product.repository.ProductTestRepository;
import ru.pt.product.repository.ProductVersionRepository;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ProductBundleServiceImpl implements ProductBundleService {

    private final ProductService productService;
    private final CalculatorService calculatorService;
    private final CoefficientService coefficientService;
    private final ProductTestService productTestService;
    private final RuleManagementService ruleManagementService;
    private final ProductTestRepository productTestRepository;
    private final ProductVersionRepository productVersionRepository;
    private final ObjectMapper objectMapper;

    public ProductBundleServiceImpl(ProductService productService,
                                    CalculatorService calculatorService,
                                    CoefficientService coefficientService,
                                    ProductTestService productTestService,
                                    RuleManagementService ruleManagementService,
                                    ProductTestRepository productTestRepository,
                                    ProductVersionRepository productVersionRepository,
                                    ObjectMapper objectMapper) {
        this.productService = productService;
        this.calculatorService = calculatorService;
        this.coefficientService = coefficientService;
        this.productTestService = productTestService;
        this.ruleManagementService = ruleManagementService;
        this.productTestRepository = productTestRepository;
        this.productVersionRepository = productVersionRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public ProductBundle export(Long tenantId, Long productId, Long versionNo) {
        ProductVersionModel product = productService.getVersion(tenantId, productId, versionNo);
        product.setCelRules(null);
        ProductBundle bundle = new ProductBundle();
        bundle.setProduct(product);
        bundle.setCalculators(exportCalculators(tenantId, productId, versionNo, product));
        bundle.setExamples(readStoredExamples(productId, versionNo));
        bundle.setCelRules(exportCelRules(tenantId, product.getCode()));
        return bundle;
    }

    @Override
    @Transactional
    public ProductVersionModel importNew(Long tenantId, ProductBundle bundle) {
        ProductVersionModel product = requireProduct(bundle);
        product.setId(null);
        product.setLockVersion(null);
        product.setCelRules(null);
        if (product.getPackages() != null) {
            for (PvPackage pkg : product.getPackages()) {
                if (pkg != null) {
                    pkg.setCalculatorId(null);
                }
            }
        }

        ProductVersionModel created = productService.create(tenantId, product);
        Map<String, Long> calculatorIds = importCalculators(
                tenantId,
                created.getId(),
                created.getCode(),
                created.getVersionNo(),
                bundle.getCalculators());
        created = writeCalculatorIds(tenantId, created, calculatorIds);
        saveExamples(tenantId, created.getId(), created.getVersionNo(), bundle.getExamples(), false);
        importCelRules(tenantId, created.getCode(), bundle.getCelRules(), false);
        return created;
    }

    @Override
    @Transactional
    public ProductVersionModel replaceDev(Long tenantId, Long productId, Long versionNo, ProductBundle bundle) {
        ProductVersionModel incoming = requireProduct(bundle);
        ProductVersionModel current = productService.getVersion(tenantId, productId, versionNo);
        OptimisticLockHolder.assertCurrent(current.getLockVersion());
        incoming.setId(productId);
        incoming.setVersionNo(versionNo);
        incoming.setVersionStatus(current.getVersionStatus());
        incoming.setCode(current.getCode());
        incoming.setName(current.getName());
        incoming.setLob(current.getLob());
        incoming.setCelRules(null);

        Map<String, Long> calculatorIds = importCalculators(
                tenantId,
                productId,
                current.getCode(),
                versionNo,
                bundle.getCalculators());
        applyCalculatorIds(incoming, calculatorIds);
        useCurrentLock(tenantId, productId, versionNo, incoming);
        ProductVersionModel updated = productService.updateVersion(tenantId, productId, versionNo, incoming);
        saveExamples(tenantId, productId, versionNo, bundle.getExamples(), true);
        importCelRules(tenantId, current.getCode(), bundle.getCelRules(), true);
        return updated;
    }

    private List<ProductBundleCalculator> exportCalculators(Long tenantId,
                                                            Long productId,
                                                            Long versionNo,
                                                            ProductVersionModel product) {
        List<ProductBundleCalculator> result = new ArrayList<>();
        if (product.getPackages() == null) {
            return result;
        }
        for (PvPackage pkg : product.getPackages()) {
            if (pkg == null || pkg.getCode() == null || pkg.getCode().isBlank()) {
                continue;
            }
            CalculatorModel calculator = calculatorService.getCalculator(tenantId, productId, versionNo, pkg.getCode());
            if (calculator == null) {
                continue;
            }
            ProductBundleCalculator item = new ProductBundleCalculator();
            item.setCalculator(calculator);
            item.setTables(exportTables(calculator));
            result.add(item);
        }
        return result;
    }

    private Map<String, List<CoefficientDataRow>> exportTables(CalculatorModel calculator) {
        Map<String, List<CoefficientDataRow>> tables = new LinkedHashMap<>();
        if (calculator.getId() == null || calculator.getCoefficients() == null) {
            return tables;
        }
        for (CoefficientDef coefficient : calculator.getCoefficients()) {
            if (coefficient == null || coefficient.getVarCode() == null || coefficient.getVarCode().isBlank()) {
                continue;
            }
            List<CoefficientDataRow> rows = coefficientService.getTable(calculator.getId(), coefficient.getVarCode());
            tables.put(coefficient.getVarCode(), rows != null ? rows : List.of());
        }
        return tables;
    }

    private Map<String, Long> importCalculators(Long tenantId,
                                                Long productId,
                                                String productCode,
                                                Long versionNo,
                                                List<ProductBundleCalculator> calculators) {
        Map<String, Long> ids = new LinkedHashMap<>();
        if (calculators == null) {
            return ids;
        }
        for (ProductBundleCalculator item : calculators) {
            if (item == null || item.getCalculator() == null) {
                continue;
            }
            CalculatorModel calculator = item.getCalculator();
            String packageNo = calculator.getPackageNo();
            if (packageNo == null || packageNo.isBlank()) {
                throw new BadRequestException("calculator.packageNo must not be empty");
            }
            CalculatorModel saved = calculatorService.getCalculator(tenantId, productId, versionNo, packageNo);
            if (saved == null) {
                saved = calculatorService.createCalculator(tenantId, productId, versionNo, packageNo, null);
            }
            calculatorService.updateCalculator(tenantId, productId, productCode, versionNo, packageNo, calculator);
            Long calculatorId = saved.getId();
            if (calculatorId == null) {
                CalculatorModel reloaded = calculatorService.getCalculator(tenantId, productId, versionNo, packageNo);
                calculatorId = reloaded != null ? reloaded.getId() : null;
            }
            if (calculatorId == null) {
                throw new BadRequestException("Calculator was not created for package " + packageNo);
            }
            ids.put(packageNo, calculatorId);
            importTables(calculatorId, item.getTables());
        }
        return ids;
    }

    private void importTables(Long calculatorId, Map<String, List<CoefficientDataRow>> tables) {
        if (tables == null) {
            return;
        }
        for (Map.Entry<String, List<CoefficientDataRow>> entry : tables.entrySet()) {
            String code = entry.getKey();
            if (code == null || code.isBlank()) {
                continue;
            }
            List<CoefficientDataRow> rows = entry.getValue() != null ? entry.getValue() : List.of();
            for (CoefficientDataRow row : rows) {
                if (row != null) {
                    row.setId(null);
                }
            }
            coefficientService.replaceTable(calculatorId, code, rows);
        }
    }

    private ProductVersionModel writeCalculatorIds(Long tenantId,
                                                   ProductVersionModel model,
                                                   Map<String, Long> calculatorIds) {
        if (!applyCalculatorIds(model, calculatorIds)) {
            return model;
        }
        if ("DEV".equals(model.getVersionStatus())) {
            useCurrentLock(tenantId, model.getId(), model.getVersionNo(), model);
            return productService.updateVersion(tenantId, model.getId(), model.getVersionNo(), model);
        }
        return writeProductJson(tenantId, model);
    }

    /**
     * Создание калькуляторов и тарифов сбрасывает persistence context и увеличивает {@code @Version}.
     * Перед {@code updateVersion} подставляем уже актуальный lock, иначе проверка примет свой flush за чужое изменение.
     */
    private void useCurrentLock(Long tenantId, Long productId, Long versionNo, ProductVersionModel model) {
        ProductVersionEntity pv = productVersionRepository
                .findByProductIdAndVersionNo(tenantId, productId, versionNo)
                .orElseThrow(() -> new NotFoundException("Version not found"));
        Long lock = pv.getLockVersion();
        model.setLockVersion(lock);
        OptimisticLockHolder.setExpected(lock);
    }

    private boolean applyCalculatorIds(ProductVersionModel model, Map<String, Long> calculatorIds) {
        if (model.getPackages() == null || calculatorIds == null || calculatorIds.isEmpty()) {
            return false;
        }
        boolean changed = false;
        for (PvPackage pkg : model.getPackages()) {
            if (pkg == null || pkg.getCode() == null) {
                continue;
            }
            Long calculatorId = calculatorIds.get(pkg.getCode());
            if (calculatorId != null) {
                pkg.setCalculatorId(calculatorId);
                changed = true;
            }
        }
        return changed;
    }

    /**
     * Запись JSON версии без проверки «только DEV»: импорт может создавать PROD-снимок.
     */
    private ProductVersionModel writeProductJson(Long tenantId, ProductVersionModel model) {
        ProductVersionEntity pv = productVersionRepository
                .findByProductIdAndVersionNo(tenantId, model.getId(), model.getVersionNo())
                .orElseThrow(() -> new NotFoundException("Version not found"));
        Long lock = model.getLockVersion();
        model.setLockVersion(null);
        try {
            pv.setProduct(objectMapper.writeValueAsString(model));
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }
        ProductVersionEntity saved = productVersionRepository.saveAndFlush(pv);
        model.setLockVersion(saved.getLockVersion() != null ? saved.getLockVersion() : lock);
        return model;
    }

    private ProductBundleExamples readStoredExamples(Long productId, Long versionNo) {
        return productTestRepository.findByProductIdAndVersionNo(productId, versionNo)
                .map(entity -> toExamples(entity))
                .orElse(null);
    }

    private ProductBundleExamples toExamples(ProductTestEntity entity) {
        JsonNode quote = readJson(entity.getQuoteExample());
        JsonNode policy = readJson(entity.getPolicyExample());
        if (quote == null && policy == null) {
            return null;
        }
        ProductBundleExamples examples = new ProductBundleExamples();
        examples.setQuote(quote);
        examples.setPolicy(policy);
        return examples;
    }

    private void saveExamples(Long tenantId,
                              Long productId,
                              Long versionNo,
                              ProductBundleExamples examples,
                              boolean replaceMissing) {
        if (examples == null) {
            return;
        }
        storeExample(tenantId, productId, versionNo, examples.getQuote(), replaceMissing, true);
        storeExample(tenantId, productId, versionNo, examples.getPolicy(), replaceMissing, false);
    }

    private void storeExample(Long tenantId,
                              Long productId,
                              Long versionNo,
                              JsonNode node,
                              boolean replaceMissing,
                              boolean quote) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            if (replaceMissing) {
                if (quote) {
                    productTestService.deleteTestQuote(tenantId, productId, versionNo);
                } else {
                    productTestService.deleteTestPolicy(tenantId, productId, versionNo);
                }
            }
            return;
        }
        String json = toStoredJson(node);
        if (json == null || json.isBlank()) {
            return;
        }
        if (quote) {
            productTestService.saveTestQuote(tenantId, productId, versionNo, json);
        } else {
            productTestService.saveTestPolicy(tenantId, productId, versionNo, json);
        }
    }

    private JsonNode readJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            if (node == null || node.isNull()) {
                return null;
            }
            return node;
        } catch (JsonProcessingException e) {
            return objectMapper.getNodeFactory().textNode(raw);
        }
    }

    private String toStoredJson(JsonNode node) {
        if (node.isTextual()) {
            return node.asText();
        }
        try {
            return objectMapper.writeValueAsString(node);
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Test example is not valid JSON");
        }
    }

    private List<RuleDto> exportCelRules(Long tenantId, String productCode) {
        List<RuleDto> rules = new ArrayList<>();
        if (productCode == null || productCode.isBlank()) {
            return rules;
        }
        for (RuleDto rule : listProductAndPackageRules(tenantId, productCode)) {
            rule.setId(null);
            rules.add(rule);
        }
        return rules;
    }

    /**
     * @param replaceMissing если блок {@code celRules} передан при замене DEV-версии,
     *                       активные правила этого продукта, которых нет в файле, деактивируются
     */
    private void importCelRules(Long tenantId,
                                String targetProductCode,
                                List<RuleDto> rules,
                                boolean replaceMissing) {
        if (rules == null || targetProductCode == null || targetProductCode.isBlank()) {
            return;
        }
        List<RuleDto> active = ruleManagementService.list(tenantId, null, null, null, "ACTIVE");
        Map<String, RuleDto> activeByCode = new LinkedHashMap<>();
        for (RuleDto existing : active) {
            if (existing.getCode() != null) {
                activeByCode.putIfAbsent(existing.getCode(), existing);
            }
        }
        Set<String> importedCodes = new HashSet<>();
        for (RuleDto rule : rules) {
            if (rule == null || rule.getScopeType() == null) {
                continue;
            }
            if (rule.getScopeType() != RuleScopeType.PRODUCT && rule.getScopeType() != RuleScopeType.PACKAGE) {
                continue;
            }
            rewriteRuleScope(rule, targetProductCode);
            rule.setId(null);
            RuleDto existing = rule.getCode() == null ? null : activeByCode.get(rule.getCode());
            if (existing == null) {
                RuleDto created = ruleManagementService.create(tenantId, rule);
                if (created.getCode() != null) {
                    activeByCode.put(created.getCode(), created);
                    importedCodes.add(created.getCode());
                }
            } else if (belongsToProduct(existing, targetProductCode)) {
                ruleManagementService.update(tenantId, existing.getId(), rule);
                if (rule.getCode() != null) {
                    importedCodes.add(rule.getCode());
                }
            } else {
                throw new BadRequestException("Active rule with code already exists: " + rule.getCode());
            }
        }
        if (!replaceMissing) {
            return;
        }
        for (RuleDto current : listProductAndPackageRules(tenantId, targetProductCode)) {
            if (current.getId() != null && current.getCode() != null && !importedCodes.contains(current.getCode())) {
                ruleManagementService.delete(tenantId, current.getId());
            }
        }
    }

    private List<RuleDto> listProductAndPackageRules(Long tenantId, String productCode) {
        List<RuleDto> result = new ArrayList<>();
        for (RuleDto rule : ruleManagementService.list(
                tenantId, null, RuleScopeType.PRODUCT, productCode, "ACTIVE")) {
            if (rule.getRuleType() != RuleType.POLICY_OPTION) {
                result.add(rule);
            }
        }
        String packagePrefix = productCode + "/";
        for (RuleDto rule : ruleManagementService.list(
                tenantId, null, RuleScopeType.PACKAGE, null, "ACTIVE")) {
            if (rule.getScopeCode() != null && rule.getScopeCode().startsWith(packagePrefix)) {
                result.add(rule);
            }
        }
        return result;
    }

    private static void rewriteRuleScope(RuleDto rule, String targetProductCode) {
        if (rule.getScopeType() == RuleScopeType.PRODUCT) {
            rule.setScopeCode(targetProductCode);
            return;
        }
        if (rule.getScopeType() != RuleScopeType.PACKAGE) {
            return;
        }
        String scope = rule.getScopeCode();
        String packageCode = scope;
        if (scope != null) {
            int slash = scope.indexOf('/');
            if (slash >= 0 && slash < scope.length() - 1) {
                packageCode = scope.substring(slash + 1);
            }
        }
        rule.setScopeCode(targetProductCode + "/" + packageCode);
    }

    private static boolean belongsToProduct(RuleDto rule, String productCode) {
        if (rule.getScopeType() == RuleScopeType.PRODUCT) {
            return productCode.equals(rule.getScopeCode());
        }
        if (rule.getScopeType() == RuleScopeType.PACKAGE) {
            return rule.getScopeCode() != null && rule.getScopeCode().startsWith(productCode + "/");
        }
        return false;
    }

    private static ProductVersionModel requireProduct(ProductBundle bundle) {
        if (bundle == null || bundle.getProduct() == null) {
            throw new BadRequestException("product must not be empty");
        }
        return bundle.getProduct();
    }
}
