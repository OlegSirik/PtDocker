package ru.pt.api.bootstrap;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.calculator.CoefficientDataRow;
import ru.pt.api.dto.calculator.CoefficientDef;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobSemantic;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.refdict.RefDataItemDto;
import ru.pt.api.dto.refdict.RefDictDto;
import ru.pt.api.http.OptimisticLockHolder;
import ru.pt.api.service.db.RefDictAdminService;
import ru.pt.api.dto.product.ProductBundle;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.dto.product.PvFile;
import ru.pt.api.dto.product.PvPackage;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.schema.ContractSchemaExportDto;
import ru.pt.api.service.calculator.CalculatorService;
import ru.pt.api.service.calculator.CoefficientService;
import ru.pt.api.service.file.FileService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.ProductBundleService;
import ru.pt.api.service.product.ProductService;
import ru.pt.api.service.product.ProductTestService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.auth.security.UserDetailsImpl;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Component
public class InitialDataBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(InitialDataBootstrapRunner.class);

    private static final Long TENANT_ID = 10L;
    /** Системный тенант — шаблон схемы договора ({@code mt_contract_model} / {@code mt_attribute_def}). */
    private static final Long SYSTEM_TENANT_ID = 1L;
    private static final Long ACCOUNT_ID = 16L;

    private static final List<String> LOB_FILES = List.of(
            "classpath:bootstrap/ACC/business-line_ACC.json",
            "classpath:bootstrap/CRD/business-line.json",
            "classpath:bootstrap/GAD/business-line.json",
            "classpath:bootstrap/PAX/business-line_PAX.json",
            "classpath:bootstrap/CRG/business-line_CRG.json",
            "classpath:bootstrap/PROP_M/lob.json",
            "classpath:bootstrap/PET/business-line_PET.json",
            "classpath:bootstrap/MED/lob.json"
    );
    private static final List<String> PRODUCT_FILES = List.of(
            "classpath:bootstrap/ACC/product_НС.json",
            "classpath:bootstrap/ACC/NS_CLASSIC/product_NS_CLASSIC.json",
            "classpath:bootstrap/CRG/product_CARGO_GENERAL.json",
            "classpath:bootstrap/CRD/product_FIK_1778243675467.json",
            "classpath:bootstrap/CRD/product_FIM_1778243744485.json"
    );

    /** Продукт вместе с калькуляторами и тарифными таблицами. */
    private static final List<String> PRODUCT_BUNDLE_FILES = List.of(
            "classpath:bootstrap/PET/product_PET.json",
            "classpath:bootstrap/GAD/product_COMPLEX_PROTECTION.json",
            "classpath:bootstrap/PROP_M/IFL_MUN.json",
            "classpath:bootstrap/MED/antimite.json",
            "classpath:bootstrap/PAX/product_pax1.json"
    );

    /** Калькуляторы отдельными файлами. Таблица грузится, если код коэффициента есть в калькуляторе и CSV лежит в bootstrap. */
    private static final List<String> CALCULATOR_FILES = List.of(
            "classpath:bootstrap/ACC/calculator__HC_0.json",
            "classpath:bootstrap/ACC/calculator__HC_1.json",
            "classpath:bootstrap/ACC/calculator__HC_2.json",
            "classpath:bootstrap/ACC/calculator__HC_3.json",
            "classpath:bootstrap/ACC/calculator__HC_4.json",
            "classpath:bootstrap/ACC/calculator__HC_5.json",
            "classpath:bootstrap/ACC/NS_CLASSIC/calculator__NS_CLASSIC.json",
            "classpath:bootstrap/GAD/calculator__1_0.json",
            "classpath:bootstrap/GAD/calculator__1_1.json",
            "classpath:bootstrap/GAD/calculator__1_2.json",
            "classpath:bootstrap/GAD/calculator__1_3.json",
            "classpath:bootstrap/GAD/calculator__1_11.json",
            "classpath:bootstrap/GAD/calculator__1_12.json",
            "classpath:bootstrap/CRG/calculator__1_0.json",
            "classpath:bootstrap/PROP_M/calc_0.json",
            "classpath:bootstrap/PROP_M/calc_1.json",
            "classpath:bootstrap/PROP_M/calc_2.json"
    );

    private static final Map<String, String> COEFFICIENT_FILES = Map.ofEntries(
            Map.entry("K_Age", "classpath:bootstrap/ACC/coefficients_K_Age.csv"),
            Map.entry("k_age", "classpath:bootstrap/ACC/coefficients_K_Age.csv"),
            Map.entry("K_Period", "classpath:bootstrap/ACC/coefficients_K_Period.csv"),
            Map.entry("k_period", "classpath:bootstrap/ACC/coefficients_K_Period.csv"),
            Map.entry("k_Nsib_Tariff", "classpath:bootstrap/ACC/coefficients_k_Nsib_Tariff.csv"),
            Map.entry("SI_ACCIDENT_Check", "classpath:bootstrap/ACC/coefficients_SI_ACCIDENT_Check.csv"),
            Map.entry("SI_DISEASE_Check", "classpath:bootstrap/ACC/coefficients_SI_DISEASE_Check.csv"),
            Map.entry("K_sport", "classpath:bootstrap/ACC/NS_CLASSIC/coefficients_K_sport.csv"),
            Map.entry("Kprof", "classpath:bootstrap/ACC/NS_CLASSIC/coefficients_Kprof.csv"),
            Map.entry("Ksport1", "classpath:bootstrap/ACC/NS_CLASSIC/coefficients_Ksport1.csv"),
            Map.entry("Ksrok", "classpath:bootstrap/ACC/NS_CLASSIC/coefficients_Ksrok.csv"),
            Map.entry("Table_DiscretSumInsured", "classpath:bootstrap/GAD/table_DiscretSumInsured.csv"),
            Map.entry("Table_DiscretPremium", "classpath:bootstrap/GAD/table_DiscretPremium.csv"),
            Map.entry("Table_PriceTypeTerms", "classpath:bootstrap/GAD/FixedTablePriceAndTypeAndTerms.csv"),
            Map.entry("Table_PriceTerms", "classpath:bootstrap/GAD/FixedTablePriceAndTerms.csv"),
            Map.entry("Tariff Purchase Protection", "classpath:bootstrap/GAD/coefficients_TariffPurchaseProtection.csv")
    );

    /** Схема договора страхования (мастер-документы Address/Document/Party не грузим). */
    private static final List<String> CONTRACT_SCHEMA_FILES = List.of(
            "classpath:bootstrap/Metadata/Insurance_contract.json"
    );

    /**
     * Печатные формы: фиксированный fileId + (productCode, fileCode[, fileName]) → classpath PDF.
     * Привязка по fileName (если задан), иначе по fileCode.
     * Перед create/import загружаются через {@link FileService} с явным id и проставляются в packages[].files.fileId.
     */
    private static final List<PrintFormPdf> PRINT_FORM_PDFS = List.of(
            new PrintFormPdf(1L, "COMPLEX_PROTECTION", "policy", "policy_gad_package_0.pdf",
                    "classpath:bootstrap/GAD/policy_gad_package_0.pdf"),
            new PrintFormPdf(4L, "COMPLEX_PROTECTION", "policy", "policy_part_2.pdf",
                    "classpath:bootstrap/GAD/policy_part_2.pdf"),
            new PrintFormPdf(2L, "NS", "policy", null, "classpath:bootstrap/ACC/policy-HC.pdf"),
            new PrintFormPdf(3L, "PET", "policy", null, "classpath:bootstrap/PET/policy_pet_package_0.pdf"),
            new PrintFormPdf(11L, "ANTIMITE", "policy", "policy_mite_package_0.pdf",
                    "classpath:bootstrap/MED/policy_mite_package_0.pdf"),
            new PrintFormPdf(12L, "PAX_1", "policy", "policy_pax_package_0.pdf",
                    "classpath:bootstrap/PAX/policy_pax_package_0.pdf")
    );

    private static final String BOOTSTRAP_TENANT_CODE = "demo";

    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final LobService lobService;
    private final ProductService productService;
    private final ProductTestService productTestService;
    private final ProductBundleService productBundleService;
    private final SchemaService schemaService;
    private final CalculatorService calculatorService;
    private final CoefficientService coefficientService;
    private final FileService fileService;
    private final RefDictAdminService refDictAdminService;

    /** productCode\\0fileCode → uploaded fileId (fallback, если fileName не задан). */
    private Map<String, Integer> printFormFileIdsByCode = Map.of();
    /** productCode\\0fileName → uploaded fileId (точный match для частей ПФ). */
    private Map<String, Integer> printFormFileIdsByName = Map.of();

    public InitialDataBootstrapRunner(ObjectMapper objectMapper,
                                      ResourceLoader resourceLoader,
                                      LobService lobService,
                                      ProductService productService,
                                      ProductTestService productTestService,
                                      ProductBundleService productBundleService,
                                      SchemaService schemaService,
                                      CalculatorService calculatorService,
                                      CoefficientService coefficientService,
                                      FileService fileService,
                                      RefDictAdminService refDictAdminService) {
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
        this.lobService = lobService;
        this.productService = productService;
        this.productTestService = productTestService;
        this.productBundleService = productBundleService;
        this.schemaService = schemaService;
        this.calculatorService = calculatorService;
        this.coefficientService = coefficientService;
        this.fileService = fileService;
        this.refDictAdminService = refDictAdminService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        // Схемы договора / master docs — из JSON (не из SQL INSERT в mt_attribute_def).
        runAsTenant(SYSTEM_TENANT_ID, () -> loadContractSchemasIfMissing(SYSTEM_TENANT_ID));
        runAsTenant(TENANT_ID, () -> loadContractSchemasIfMissing(TENANT_ID));
        runAsSystem(() -> {
            uploadPrintFormPdfs();
            loadLobs(LOB_FILES);
            mergeLobAgentMetadata(LOB_FILES);
            ensurePetSpeciesDictionary();
            loadProducts(PRODUCT_FILES);
            loadProductBundles(PRODUCT_BUNDLE_FILES);
            loadStandaloneCalculators(CALCULATOR_FILES);
            saveTestExamples(TENANT_ID, "CARGO_GENERAL", 1L, "classpath:bootstrap/CRG/test-quote.json", "classpath:bootstrap/CRG/test-policy.json");
        });
    }

    private void saveTestExamples(Long tenantId, String productCode, Long versionNo, String quoteJsonFile, String policyJsonFile) {
        Long productId = productService.getProductByCode(TENANT_ID, productCode, true).getId();

        if (productId == null) {
            log.warn("Product not found: {}", productCode);
            return;
        }

        String quoteJson = readTextResource(quoteJsonFile);
        String policyJson = readTextResource(policyJsonFile);
        productTestService.saveTestQuote(tenantId, productId, versionNo, quoteJson);
        productTestService.saveTestPolicy(tenantId, productId, versionNo, policyJson);
        log.info(
                "Saved product test quote/policy: productId={} versionNo={} quoteFile={} policyFile={}",
                productId,
                versionNo,
                quoteJsonFile,
                policyJsonFile
        );
    }

    private void loadContractSchemasIfMissing(Long tenantId) {
        for (String location : CONTRACT_SCHEMA_FILES) {
            loadContractSchemaIfMissing(tenantId, location);
        }
    }

    /**
     * Загрузка схемы договора из JSON в тенант, только если атрибутов для {@code code} ещё нет
     * (наличие строки в {@code mt_contract_model} без attrs не считается загруженной схемой).
     */
    private void loadContractSchemaIfMissing(Long tenantId, String location) {
        try {
            ContractSchemaExportDto payload = readResource(location, ContractSchemaExportDto.class);
            if (payload.getCode() == null || payload.getCode().isBlank()) {
                log.warn("Contract schema JSON without code, skip: {}", location);
                return;
            }
            String code = payload.getCode().trim();
            List<LobVar> attrs = schemaService.getAttributes(tenantId, code);
            if (attrs != null && !attrs.isEmpty()) {
                log.info(
                        "Contract schema attrs already present, skip load: tenantId={} code={} count={}",
                        tenantId,
                        code,
                        attrs.size());
                return;
            }
            schemaService.importContractSchema(tenantId, payload);
            log.info("Contract schema loaded: tenantId={} file={} code={}", tenantId, location, code);
        } catch (Exception e) {
            log.warn("Contract schema cannot be loaded: tenantId={} file={}", tenantId, location);
            log.warn("Error: {}", e.getMessage());
        }
    }

    private void loadLobs(List<String> resources) {
        for (String location : resources) {
            try {
                LobModel model = readResource(location, LobModel.class);
                lobService.create(TENANT_ID, model);
                log.info("LOB loaded: {} code={}", location, model.getMpCode());
            } catch (Exception e) {
                log.warn("LOB already exists in system or cannot be loaded: {}", location);
                log.warn("Error: {}", e.getMessage());
            }
        }
    }

    private void mergeLobAgentMetadata(List<String> resources) {
        for (String location : resources) {
            try {
                LobModel bootstrap = readResource(location, LobModel.class);
                LobModel existing = lobService.getByCode(TENANT_ID, bootstrap.getMpCode());
                if (existing == null) {
                    continue;
                }
                boolean changed = false;
                if ((existing.getMpDescription() == null || existing.getMpDescription().isBlank())
                        && bootstrap.getMpDescription() != null && !bootstrap.getMpDescription().isBlank()) {
                    existing.setMpDescription(bootstrap.getMpDescription());
                    changed = true;
                }
                if (isSemanticEmpty(existing.getMpSemantic()) && !isSemanticEmpty(bootstrap.getMpSemantic())) {
                    existing.setMpSemantic(bootstrap.getMpSemantic());
                    changed = true;
                }
                if ("PET".equals(existing.getMpCode()) && existing.getMpVars() != null) {
                    for (LobVar var : existing.getMpVars()) {
                        if (var != null && "io_pet_species".equals(var.getVarCode())
                                && (var.getVarList() == null || var.getVarList().isBlank())) {
                            var.setVarList("petSpecies");
                            changed = true;
                        }
                    }
                }
                if (!changed) {
                    continue;
                }
                OptimisticLockHolder.setExpected(existing.getLockVersion());
                lobService.update(TENANT_ID, existing);
                log.info("LOB agent metadata merged: {}", existing.getMpCode());
            } catch (Exception e) {
                log.warn("LOB agent metadata cannot be merged: {}", location);
                log.warn("Error: {}", e.getMessage());
            } finally {
                OptimisticLockHolder.clear();
            }
        }
    }

    private void ensurePetSpeciesDictionary() {
        try {
            boolean exists = refDictAdminService.listDicts(TENANT_ID).stream()
                    .anyMatch(dict -> dict != null && "petSpecies".equals(dict.getCode()));
            if (!exists) {
                refDictAdminService.createDict(TENANT_ID, new RefDictDto("petSpecies", "Вид домашнего животного"));
            }
            List<RefDataItemDto> items = refDictAdminService.listData(TENANT_ID, "petSpecies");
            boolean hasDog = items.stream().anyMatch(item -> item != null && "DOG".equals(item.getCode()));
            boolean hasCat = items.stream().anyMatch(item -> item != null && "CAT".equals(item.getCode()));
            if (!hasDog) {
                refDictAdminService.createData(TENANT_ID, "petSpecies", new RefDataItemDto("DOG", "Собака"));
            }
            if (!hasCat) {
                refDictAdminService.createData(TENANT_ID, "petSpecies", new RefDataItemDto("CAT", "Кошка"));
            }
        } catch (Exception e) {
            log.warn("petSpecies dictionary cannot be ensured: {}", e.getMessage());
        }
    }

    private static boolean isSemanticEmpty(LobSemantic semantic) {
        if (semantic == null) {
            return true;
        }
        return isBlankList(semantic.getSynonyms())
                && isBlankList(semantic.getExamples())
                && isBlankList(semantic.getNegativeExamples());
    }

    private static boolean isBlankList(List<String> values) {
        return values == null || values.stream().allMatch(value -> value == null || value.isBlank());
    }

    private void loadProductBundles(List<String> resources) {
        for (String location : resources) {
            loadProductBundle(location);
        }
    }

    private void loadProductBundle(String location) {
        try {
            ProductBundle bundle = readResource(location, ProductBundle.class);
            if (bundle.getProduct() == null
                    || bundle.getProduct().getCode() == null
                    || bundle.getProduct().getVersionNo() == null) {
                log.warn("Product bundle missing product code/versionNo: {}", location);
                return;
            }
            if (productBundleExists(bundle.getProduct().getCode(), bundle.getProduct().getVersionNo())) {
                log.warn("Product bundle already exists in system, skip: {}", location);
                return;
            }
            bindPrintFormFileIds(bundle.getProduct());
            productBundleService.importNew(TENANT_ID, bundle);
            log.info("Product bundle loaded: {}", location);
        } catch (Exception e) {
            log.warn("Product bundle cannot be loaded: {}", location);
            log.warn("Error: {}", e.getMessage());
        }
    }

    private boolean productBundleExists(String code, Long versionNo) {
        try {
            productService.getProductByCodeAndVersionNo(TENANT_ID, code, versionNo);
            return true;
        } catch (NotFoundException | NoSuchElementException e) {
            return false;
        }
    }

    private void loadStandaloneCalculators(List<String> resources) {
        for (String location : resources) {
            loadCalculatorFile(location);
        }
    }

    private void loadCalculatorFile(String location) {
        try {
            CalculatorModel model = readResource(location, CalculatorModel.class);
            if (model.getProductCode() == null || model.getProductCode().isBlank()
                    || model.getVersionNo() == null || model.getPackageNo() == null) {
                log.warn("Calculator JSON missing productCode/versionNo/packageNo: {}", location);
                return;
            }
            ProductVersionModel product = productService.getProductByCodeAndVersionNo(
                    TENANT_ID, model.getProductCode(), model.getVersionNo());
            Long productId = product.getId();
            if (productId == null) {
                log.warn("Cannot resolve productId for calculator: {}", location);
                return;
            }
            CalculatorModel existing = calculatorService.getCalculator(
                    TENANT_ID, productId, model.getVersionNo(), model.getPackageNo());
            Long calculatorId;
            if (existing != null && existing.getId() != null) {
                calculatorId = existing.getId();
                log.info("Calculator already exists, keep definition: {} id={}", location, calculatorId);
            } else {
                calculatorId = calculatorService.createCalculator(
                        TENANT_ID, productId, model.getVersionNo(), model.getPackageNo(), null).getId();
                calculatorService.updateCalculator(
                        TENANT_ID,
                        productId,
                        model.getProductCode(),
                        model.getVersionNo(),
                        model.getPackageNo(),
                        model);
                log.info("Calculator loaded: {} id={} packageNo={}", location, calculatorId, model.getPackageNo());
            }
            if (model.getCoefficients() == null) {
                return;
            }
            for (CoefficientDef coefficient : model.getCoefficients()) {
                if (coefficient == null || coefficient.getVarCode() == null) {
                    continue;
                }
                String csv = COEFFICIENT_FILES.get(coefficient.getVarCode());
                if (csv != null) {
                    loadCoefficients(calculatorId, coefficient.getVarCode(), csv);
                }
            }
        } catch (Exception e) {
            log.warn("Calculator cannot be loaded: {}", location);
            log.warn("Error: {}", e.getMessage());
        }
    }

    private void loadCoefficients(Long calculatorId, String coeffName, String filename) {
        if (calculatorId == null || coeffName == null || coeffName.isBlank()) {
            return;
        }
        try {
            List<CoefficientDataRow> rows = readCoefficientCsv(filename);
            if (rows.isEmpty()) {
                log.warn("No coefficient rows in file: {}", filename);
                return;
            }
            coefficientService.replaceTable(calculatorId, coeffName, rows);
            log.info("Coefficients loaded: {} code={} rows={} calculatorId={}", filename, coeffName, rows.size(), calculatorId);
        } catch (Exception e) {
            log.warn("Coefficient cannot be loaded: {} code={}", filename, coeffName);
            log.warn("Error: {}", e.getMessage());
        }
    }

    private List<CoefficientDataRow> readCoefficientCsv(String location) {
        try {
            Resource resource = resourceLoader.getResource(location);
            if (!resource.exists()) {
                throw new IllegalStateException("Coefficient CSV not found: " + location);
            }
            try (InputStream is = resource.getInputStream();
                 BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                List<CoefficientDataRow> rows = new ArrayList<>();
                String line;
                int lineNo = 0;
                while ((line = reader.readLine()) != null) {
                    lineNo++;
                    if (lineNo == 1 || line.isBlank()) {
                        continue;
                    }
                    String[] cols = line.trim().split(",", -1);
                    if (cols.length < 2) {
                        continue;
                    }
                    CoefficientDataRow row = new CoefficientDataRow();
                    List<String> conditions = new ArrayList<>();
                    for (int i = 0; i < cols.length - 1; i++) {
                        conditions.add(cleanCsvCell(cols[i]));
                    }
                    row.setConditionValue(conditions);
                    row.setResultValue(parseResultValue(cleanCsvCell(cols[cols.length - 1])));
                    rows.add(row);
                }
                return rows;
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to read coefficient CSV: " + location, e);
        }
    }

    private static String cleanCsvCell(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        return value;
    }

    private BigDecimal parseResultValue(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().replace("\"", "").replace(" ", "").replace(",", ".");
        if (normalized.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException e) {
            log.warn("Invalid coefficient result value: '{}', using null", raw);
            return null;
        }
    }

    private void loadProducts(List<String> resources) {
        for (String location : resources) {
            try {
                ProductVersionModel model = readResource(location, ProductVersionModel.class);
                bindPrintFormFileIds(model);
                productService.create(TENANT_ID, model);
                log.info("Product loaded: {} code={}", location, model.getCode());
            } catch (Exception e) {
                log.warn("Product already exists in system or cannot be loaded: {}", location);
                log.warn("Error: {}", e.getMessage());
            }
        }
    }

    /**
     * Загрузка PDF печатных форм из classpath с фиксированными id.
     * Заполняет {@link #printFormFileIdsByName} и {@link #printFormFileIdsByCode}.
     */
    private void uploadPrintFormPdfs() {
        Map<String, Integer> byCode = new HashMap<>();
        Map<String, Integer> byName = new HashMap<>();
        Map<Long, Integer> uploadedByFixedId = new LinkedHashMap<>();
        for (PrintFormPdf pdf : PRINT_FORM_PDFS) {
            if (pdf.fileId() <= 0
                    || pdf.productCode() == null || pdf.productCode().isBlank()
                    || pdf.fileCode() == null || pdf.fileCode().isBlank()
                    || pdf.classpath() == null || pdf.classpath().isBlank()) {
                continue;
            }
            Integer fileId = uploadedByFixedId.get(pdf.fileId());
            if (fileId == null) {
                fileId = uploadOnePrintFormPdf(pdf.classpath(), pdf.fileId());
                if (fileId == null) {
                    continue;
                }
                uploadedByFixedId.put(pdf.fileId(), fileId);
            }
            if (pdf.fileName() != null && !pdf.fileName().isBlank()) {
                byName.put(printFormKey(pdf.productCode(), pdf.fileName()), fileId);
            } else {
                byCode.put(printFormKey(pdf.productCode(), pdf.fileCode()), fileId);
            }
            log.info(
                    "Print form PDF bound: productCode={} fileCode={} fileName={} fileId={} resource={}",
                    pdf.productCode(),
                    pdf.fileCode(),
                    pdf.fileName(),
                    fileId,
                    pdf.classpath());
        }
        printFormFileIdsByCode = byCode;
        printFormFileIdsByName = byName;
    }

    private Integer uploadOnePrintFormPdf(String classpath, long fixedId) {
        try {
            Resource resource = resourceLoader.getResource(classpath);
            if (!resource.exists()) {
                log.warn("Print form PDF not found: {}", classpath);
                return null;
            }
            byte[] bytes;
            try (InputStream is = resource.getInputStream()) {
                bytes = is.readAllBytes();
            }
            String filename = resource.getFilename() != null ? resource.getFilename() : "form.pdf";
            Long id = fileService.uploadFile(
                    BOOTSTRAP_TENANT_CODE,
                    new ByteArrayInputStream(bytes),
                    filename,
                    "application/pdf",
                    (long) bytes.length,
                    fixedId);
            if (id == null) {
                log.warn("Print form PDF upload returned null id: {}", classpath);
                return null;
            }
            log.info("Print form PDF uploaded: {} fileId={} size={}", classpath, id, bytes.length);
            return id.intValue();
        } catch (Exception e) {
            log.warn("Print form PDF cannot be uploaded: {}", classpath);
            log.warn("Error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Проставляет fileId из bootstrap-реестра при совпадении.
     * Значение fileId из JSON сохраняется, если в реестре нет привязки.
     */
    private void bindPrintFormFileIds(ProductVersionModel product) {
        if (product == null || product.getPackages() == null) {
            return;
        }
        String productCode = product.getCode();
        for (PvPackage pkg : product.getPackages()) {
            if (pkg == null || pkg.getFiles() == null) {
                continue;
            }
            for (PvFile file : pkg.getFiles()) {
                if (file == null) {
                    continue;
                }
                Integer boundId = null;
                if (productCode != null) {
                    if (file.getFileName() != null && !file.getFileName().isBlank()) {
                        boundId = printFormFileIdsByName.get(printFormKey(productCode, file.getFileName()));
                    }
                    if (boundId == null && file.getFileCode() != null) {
                        boundId = printFormFileIdsByCode.get(printFormKey(productCode, file.getFileCode()));
                    }
                }
                if (boundId != null) {
                    file.setFileId(boundId);
                }
            }
        }
    }

    private static String printFormKey(String productCode, String fileCode) {
        return productCode.trim() + '\0' + fileCode.trim();
    }

    private record PrintFormPdf(
            long fileId,
            String productCode,
            String fileCode,
            String fileName,
            String classpath) {
    }

    private <T> T readResource(String location, Class<T> type) {
        try {
            Resource resource = resourceLoader.getResource(location);
            if (!resource.exists()) {
                throw new IllegalStateException("Bootstrap resource not found: " + location);
            }
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, type);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load bootstrap resource: " + location, e);
        }
    }

    private String readTextResource(String location) {
        try {
            Resource resource = resourceLoader.getResource(location);
            if (!resource.exists()) {
                throw new IllegalStateException("Bootstrap text resource not found: " + location);
            }
            try (InputStream is = resource.getInputStream()) {
                return new String(is.readAllBytes(), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load bootstrap text resource: " + location, e);
        }
    }

    private void runAsSystem(Runnable action) {
        runAsTenant(TENANT_ID, action);
    }

    private void runAsTenant(Long tenantId, Runnable action) {
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        UserDetailsImpl systemUser = new UserDetailsImpl(
                ACCOUNT_ID,          // id
                "bootstrap-system",  // username
                tenantId.equals(SYSTEM_TENANT_ID) ? "system" : "demo", // tenantCode
                tenantId,            // tenantId
                ACCOUNT_ID,          // accountId
                "bootstrap",         // accountName
                12L,                 // clientId
                "sys",               // clientName
                "PRODUCT_ADMIN",     // userRole — нужен FILE MANAGE для upload PDF
                new HashSet<>(),     // productRoles
                true,                // isDefault
                tenantId,            // actingAccountId (TENANT check: isParent(acting, tenantId))
                String.valueOf(ACCOUNT_ID) // accountPath
        );
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                systemUser,
                "N/A",
                systemUser.getAuthorities()
        ));
        SecurityContextHolder.setContext(context);
        try {
            action.run();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }
}

