package ru.pt.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import io.micrometer.common.util.StringUtils;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Propagation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;

import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.ConflictException;
import ru.pt.api.http.OptimisticLockHolder;
import ru.pt.api.dto.exception.ForbiddenException;
import ru.pt.api.dto.exception.InternalServerErrorException;
import ru.pt.api.dto.numbers.NumberGeneratorDescription;
import ru.pt.api.dto.product.*;
import ru.pt.api.service.numbers.NumberGeneratorService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.PolicyFormService;
import ru.pt.api.service.product.ProductService;
import ru.pt.api.service.product.ProductServiceCRUD;
import ru.pt.api.service.product.ProductSemanticService;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.product.entity.AttributeDefEntity;
import ru.pt.product.entity.ProductEntity;
import ru.pt.product.entity.ProductVersionEntity;

import ru.pt.product.repository.ProductRepository;
import ru.pt.product.repository.ProductVersionRepository;

import ru.pt.product.utils.ProductMapper;

import java.time.Duration;
import java.time.LocalTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAmount;
import java.util.*;
import java.util.stream.Collectors;

import org.hibernate.grammars.hql.HqlParser;

import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.exception.UnprocessableEntityException;

import org.springframework.context.annotation.Lazy;

import lombok.RequiredArgsConstructor;

import jakarta.persistence.Id;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.auth.AuthZ.Action;
import ru.pt.api.service.auth.AuthZ.ResourceType;
import ru.pt.api.service.calculator.CalculatorService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.product.repository.AttributeDefRepository;

import ru.pt.api.dto.refs.RecordStatus;
import ru.pt.product.repository.InsuranceCompanyRepository;
import ru.pt.auth.service.AccountDataService;
import ru.pt.api.dto.auth.ProductRole;
import ru.pt.api.service.auth.AccountService;
import ru.pt.api.service.rules.RuleManagementService;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private final Logger log = LoggerFactory.getLogger(ProductServiceImpl.class);

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final LobService lobService;
    private final ObjectMapper objectMapper;
    private final ProductVersionRepository productVersionRepository;
    private final NumberGeneratorService numberGeneratorService;
    private final SecurityContextHelper securityContextHelper;
    private final AuthorizationService authService;
    private final CalculatorService calculatorService;
    private final ProductServiceCRUD productServiceCRUD;   
    private final InsuranceCompanyRepository insuranceCompanyRepository;
    private final AttributeDefRepository attributeDefRepository;
    private final SchemaService schemaService;
    private final AccountDataService accountDataService;
    private final AccountService accountService;
    private final RuleManagementService ruleManagementService;
    private final ProductDocumentationGenerator productDocumentationGenerator;
    private final ProductSemanticService productSemanticService;
    private final PolicyFormService policyFormService;
    private final ProductDevVarsAssembler productDevVarsAssembler;
    /**
     * Get current authenticated user from security context
     * @return AuthenticatedUser representing the current user
     * @throws ru.pt.api.dto.exception.BadRequestException if user is not authenticated
     */
    protected AuthenticatedUser getCurrentUser() {
        return securityContextHelper.getAuthenticatedUser()
                .orElseThrow(() -> new BadRequestException("Unable to get current user from context"));
    }

    private void assertInsCompanyBelongsToTenant(Long tid, Long insCompanyId) {
        if (insCompanyId == null) {
            return;
        }
        insuranceCompanyRepository.findByTidAndId(tid, insCompanyId)
                .orElseThrow(() -> new BadRequestException("Insurance company not found for tenant: " + insCompanyId));
    }

    @Override
    public List<Product> listSummaries(Long tenantId, Long insComp) {
//getProductRolesByAccountIdRaw
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            null,   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.LIST);

        List<Product> products = productRepository.listActiveSummaries(tenantId, insComp).stream()
                .map(r -> {
                    Product product = new Product();
                    product.setId((Long) r[0]);
                    product.setLob((String) r[1]);
                    product.setCode((String) r[2]);
                    product.setName((String) r[3]);
                    product.setProdVersionNo((Long) r[4]);
                    product.setDevVersionNo((Long) r[5]);
                    product.setInsCompanyId((Long) r[6]);
                    return product;
                })
                .collect(Collectors.toList());
        
        List<ProductRole> productRoles = accountDataService.getProductRolesByAccountIdRaw( getCurrentUser().getAccountId() );
        Set<Long> allowedProductIds = productRoles.stream()
                .map(ProductRole::roleProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        products.removeIf(product -> !allowedProductIds.contains(product.getId()));

        return products;
    }

    @Override
    @Transactional
    public ProductVersionModel create(Long tenantId, ProductVersionModel productVersionModel) {

        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            null,  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.MANAGE);

        if (StringUtils.isBlank(productVersionModel.getLob())) {
            throw new BadRequestException("lob must not be empty");
        }

        if (StringUtils.isBlank(productVersionModel.getCode())) {
            throw new BadRequestException("code must not be empty");
        }
        if (StringUtils.isBlank(productVersionModel.getName())) {
            throw new BadRequestException("name must not be empty");
        }

        ProductEntity product = new ProductEntity();
        product.setTId(tenantId);
        
        var versionStatus = productVersionModel.getVersionStatus();
        if ( versionStatus == null || versionStatus.isEmpty()) {
            productVersionModel.setVersionStatus("DEV");
            versionStatus = "DEV";
            
        }
        if (versionStatus!= null && versionStatus.equals("PROD")) {
            product.setProdVersionNo(productVersionModel.getVersionNo());
        } else {
            product.setDevVersionNo(productVersionModel.getVersionNo());
        }
        product.setRecordStatus(RecordStatus.ACTIVE.getValue());
        product.setLob(productVersionModel.getLob());
        product.setCode(productVersionModel.getCode());
        product.setName(productVersionModel.getName());
        assertInsCompanyBelongsToTenant(tenantId, productVersionModel.getInsCompanyId());
        product.setInsCompanyId(productVersionModel.getInsCompanyId());
        var saved = productRepository.save(product);

        productVersionModel.setId(saved.getId());

        if (productVersionModel.getQuoteValidator() == null) {
            productVersionModel.setQuoteValidator(new ArrayList<>());
        }
        if (productVersionModel.getSaveValidator() == null) {
            productVersionModel.setSaveValidator(new ArrayList<>());
        }
        if (productVersionModel.getPackages() == null) {
            productVersionModel.setPackages(new ArrayList<>());
        }

        if (productVersionModel.getPackages().isEmpty()) {
            PvPackage pvPackage = new PvPackage();
            pvPackage.setCode("0");
            pvPackage.setName("0");
            productVersionModel.getPackages().add(pvPackage);
            pvPackage.setCovers(new ArrayList<>());
            pvPackage.setFiles(new ArrayList<>());
        }

        ProductVersionEntity pv = new ProductVersionEntity();
        pv.setProductId(saved.getId());
        pv.setVersionNo(productVersionModel.getVersionNo());
        pv.setTid(tenantId);
        pv.setProduct("{}");
        pv.setId(productVersionRepository.nextId());

        log.info("Saving product version {} {} {} {}", pv.getId(), pv.getVersionNo(), pv.getTid(), pv.getProductId());
        productVersionRepository.save(pv);
        log.info("Saved product version {} {} {} {}", pv.getId(), pv.getVersionNo(), pv.getTid(), pv.getProductId());

        log.info("Getting lob data by code {}", productVersionModel.getLob());

        List<PvVar> requestedOverlay = productVersionModel.getVars();
        LobModel lob = lobService.getByCode(tenantId, productVersionModel.getLob());
        if (lob != null && lob.getMpVars() != null) {
            productVersionModel.setVars(mergeLobVarsWithProductOverlay(lob.getMpVars(), requestedOverlay));
        } else {
            log.warn("No variables copied from lob!!");
            productVersionModel.setVars(new ArrayList<>());
        }
        if (lob != null && lob.getMpFiles() != null && productVersionModel.getPackages() != null) {
            for (PvPackage pkg : productVersionModel.getPackages()) {
                if (pkg.getFiles() == null) {
                    pkg.setFiles(new ArrayList<>());
                }
                if (pkg.getFiles().isEmpty()) {
                    lob.getMpFiles().forEach(f -> {
                        PvFile file = new PvFile();
                        file.setFileCode(f.getFileCode());
                        file.setFileName(f.getFilename());
                        file.setFileRenderType(PvFile.RENDER_FORM);
                        pkg.getFiles().add(file);
                    });
                }
            }
        }



//        productVersionModel.setPhType( lob.getMpPhType() );
//        productVersionModel.setIoType( lob.getMpInsObjectType() );

        // если numberGeneratorDescription не задан, то создать его
        if (productVersionModel.getNumberGeneratorDescription() == null) {
            productVersionModel.setNumberGeneratorDescription(new NumberGeneratorDescription());
        }
        // создать number generator
        var numberGeneratorDescription = createNumberGeneratorDescription(productVersionModel);
        numberGeneratorService.create(tenantId, numberGeneratorDescription);

        // установить id number generator в productVersionModel
        productVersionModel.getNumberGeneratorDescription().setId(numberGeneratorDescription.getId());

        assertPolicyFormAllowed(tenantId, productVersionModel);
        clearNotNullValueRight(productVersionModel);

        String productJson;
        try {
            productJson = objectMapper.writeValueAsString(productVersionModel);
        } catch (JsonProcessingException e) {
            // TODO exception handling
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }
        pv.setProduct(productJson);

        ProductVersionEntity savedVersion = productVersionRepository.save(pv);
        productVersionModel.setLockVersion(savedVersion.getLockVersion());
        
        // Для каждого пакета создать пустой калькулятор
/* 
        productVersionModel.getPackages().forEach(pkg -> {
            CalculatorModel calc = calculatorService.createCalculatorIfMissing(
                tenantId,
                saved.getId(),
                productVersionModel.getCode(),
                productVersionModel.getVersionNo(),
                pkg.getCode()
            );
            pkg.setCalculatorId(calc.getId());
        });
*/
        
        ProductRole productRole = new ProductRole(
                null,           // id
                tenantId,       // tid
                null,           // clientId
                tenantId,       // accountId
                saved.getId(),  // roleProductId
                null,           // roleProductName
                tenantId,       // roleAccountId
                true,           // canRead
                true,           // canQuote
                true,           // canPolicy
                true,           // canAddendum
                true,           // canCancel
                true            // canProlongate
        );
        accountService.grantProduct( tenantId, productRole);
        return productVersionModel;
    }

    @Override
    @Transactional
    public ProductVersionModel publishToProd(Long tenantId, Long productId, Long versionNo) {

        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(productId),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.GO2PROD);

        ProductEntity product = productRepository.findById(tenantId, productId)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        if (product.getDevVersionNo() == null) {
            throw new UnprocessableEntityException("No dev version to publish");
        }
        if (!product.getDevVersionNo().equals(versionNo)) {
            throw new UnprocessableEntityException(
                    "Only current DEV version " + product.getDevVersionNo() + " can be published");
        }
        ProductVersionEntity pv = productVersionRepository.findByProductIdAndVersionNo(tenantId, productId, product.getDevVersionNo())
                .orElseThrow(() -> new NotFoundException("Version not found"));
        OptimisticLockHolder.assertCurrent(pv.getLockVersion());
        ProductVersionModel productVersionModel;
        try {
            productVersionModel = objectMapper.readValue(pv.getProduct(), ProductVersionModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }
        // Freeze full snapshot: current LOB plus product overlay.
        // Semantic profile is generated only at publication, from the exact frozen configuration.
        productDevVarsAssembler.applyIfDev(tenantId, productVersionModel);
        clearNotNullValueRight(productVersionModel);
        productVersionModel.setSemanticDescription(
                productSemanticService.generate(tenantId, productVersionModel));
        productVersionModel.setVersionStatus("PROD");
        productVersionModel.setVersionNo(versionNo);
        productVersionModel.setLockVersion(null);
        try {
            pv.setProduct(objectMapper.writeValueAsString(productVersionModel));
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }

        productVersionRepository.save(pv);

        product.setProdVersionNo(product.getDevVersionNo());
        product.setDevVersionNo(null);
        productRepository.save(product);

        Long prodVer = product.getProdVersionNo();
        return getVersion(tenantId, productId, prodVer != null ? prodVer : null);
    }

    @Override
    public ProductVersionModel getVersion(Long tenantId, Long productId, Long versionNo) {
        authService.check(
            getCurrentUser(),
            ResourceType.PRODUCT,
            String.valueOf(productId),
            tenantId,
            Action.VIEW);

        ProductVersionModel model = productServiceCRUD.getVersion(tenantId, productId, versionNo);
        clearNotNullValueRight(model);
        attachCelRules(model, tenantId);
        return model;
    }

    @Override
    @Transactional
    public ProductVersionModel createVersionFrom(Long tenantId, Long productId, Long versionNo) {
        
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(productId),
            tenantId,
            Action.CREATE);
/*
Создание новой версии продукта на основе текущей весрии с прода и версии линии бизнеса.
Словарь данных копируется из линии бизнеса
Атрибуты которых нет в продукте помечаются как удаленные
*/
        ProductEntity product = productRepository.findById(tenantId, productId)
                .orElseThrow(() -> new NotFoundException("Product not found"));

        if (product.getDevVersionNo() != null) {
            throw new UnprocessableEntityException("only one version can be in dev status");
        }

        Long prodVersionNo = product.getProdVersionNo();
        if (prodVersionNo == null) {
            throw new UnprocessableEntityException("No prod version to create from");
        }
        if (!prodVersionNo.equals(versionNo)) {
            throw new UnprocessableEntityException(
                    "New version can only be created from prod version " + prodVersionNo);
        }

        Long sourceVersion = prodVersionNo;
        Long newVersion = prodVersionNo + 1;

        if (productVersionRepository.findByProductIdAndVersionNo(tenantId, productId, newVersion).isPresent()) {
            throw new UnprocessableEntityException("Version already exists: " + newVersion);
        }

        String productVersionJson = productVersionRepository.findByProductIdAndVersionNo(tenantId, productId, sourceVersion)
                .orElseThrow(() -> new NotFoundException("Base version not found"))
                .getProduct();

        ProductVersionModel productVersionModel;
        try {
            productVersionModel = objectMapper.readValue(productVersionJson, ProductVersionModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }

        LobModel lob = lobService.getByCode(tenantId, productVersionModel.getLob());
        List<PvVar> previousOverlays = productVersionModel.getVars();
        if (lob != null && lob.getMpVars() != null) {
            productVersionModel.setVars(mergeLobVarsWithProductOverlay(lob.getMpVars(), previousOverlays));
        } else {
            productVersionModel.setVars(new ArrayList<>());
        }

        productVersionModel.setVersionNo(newVersion);
        productVersionModel.setVersionStatus("DEV");
        productVersionModel.setInsCompanyId(product.getInsCompanyId());
        // New DEV snapshot may use a changed LOB context; require a fresh semantic profile.
        productVersionModel.setSemanticDescription(null);
        clearNotNullValueRight(productVersionModel);

        ProductVersionEntity pv = new ProductVersionEntity();
        pv.setId(productVersionRepository.nextId());
        pv.setProductId(productId);
        pv.setVersionNo(newVersion);
        pv.setTid(tenantId);
        try {
            pv.setProduct(objectMapper.writeValueAsString(productVersionModel));
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }
        ProductVersionEntity savedVersion = productVersionRepository.save(pv);
        productVersionModel.setLockVersion(savedVersion.getLockVersion());

        product.setDevVersionNo(newVersion);
        productRepository.save(product);

        // Copy calculators for each package from prod version to new version
        productVersionModel.getPackages().forEach(pkg ->
            calculatorService.copyCalculator(tenantId, productId, sourceVersion, pkg.getCode(), newVersion)
        );

        return productVersionModel;
    }

    @Override
    public ProductVersionModel updateVersion(Long tenantId, Long productId, Long versionNo, ProductVersionModel newProductVersionModel) {
        
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            productId.toString(),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.MANAGE);

        ProductEntity product = productRepository.findById(tenantId, productId)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        if (product.getDevVersionNo() == null || !product.getDevVersionNo().equals(versionNo)) {
            throw new UnprocessableEntityException("only dev version can be updated");
        }

        newProductVersionModel.setId(productId);
        newProductVersionModel.setVersionNo(versionNo);
        newProductVersionModel.setVersionStatus("DEV");

        ProductVersionEntity pv = productVersionRepository.findByProductIdAndVersionNo(tenantId, productId, versionNo)
                .orElseThrow(() -> new NotFoundException("Version not found"));

        if (newProductVersionModel.getLockVersion() == null) {
            newProductVersionModel.setLockVersion(OptimisticLockHolder.getExpected());
        }
        OptimisticLockHolder.assertCurrent(pv.getLockVersion());

        ProductVersionModel previousProductVersionModel;
        try {
            previousProductVersionModel = objectMapper.readValue(pv.getProduct(), ProductVersionModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading current product version model from JSON", e);
        }
        boolean semanticInputsChanged = !sameSemanticInputs(
                previousProductVersionModel, newProductVersionModel);

        if (newProductVersionModel.getLockVersion() != null
                && pv.getLockVersion() != null
                && !newProductVersionModel.getLockVersion().equals(pv.getLockVersion())) {
            throw new ConflictException(
                    "Product version was modified by another request (lockVersion mismatch)");
        }

        if ( versionNo == 1 ) {
                    // code
            product.setCode(newProductVersionModel.getCode());
        }
        
        product.setName(newProductVersionModel.getName());
        product.setInsCompanyId(newProductVersionModel.getInsCompanyId());
        
        
        assertInsCompanyBelongsToTenant(tenantId, newProductVersionModel.getInsCompanyId());
        product.setInsCompanyId(newProductVersionModel.getInsCompanyId());
        productRepository.save(product);

        assertPolicyFormAllowed(tenantId, newProductVersionModel);
        clearNotNullValueRight(newProductVersionModel);

        // Do not keep a semantic profile generated from an older business configuration.
        if (semanticInputsChanged) {
            newProductVersionModel.setSemanticDescription(null);
        } else if (newProductVersionModel.getSemanticDescription() == null) {
            // The field is server-managed: preserve it if an older client omitted it.
            newProductVersionModel.setSemanticDescription(previousProductVersionModel.getSemanticDescription());
        }

        Long lock = newProductVersionModel.getLockVersion();
        newProductVersionModel.setLockVersion(null);
        String newProductVersionJson;
        try {
            newProductVersionJson = objectMapper.writeValueAsString(newProductVersionModel);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }

        pv.setProduct(newProductVersionJson);
        // flush so @Version is incremented before we return lockVersion to the client
        ProductVersionEntity saved = productVersionRepository.saveAndFlush(pv);
        newProductVersionModel.setLockVersion(saved.getLockVersion() != null ? saved.getLockVersion() : lock);
/* 
        newProductVersionModel.getPackages().forEach(pkg ->
            calculatorService.createCalculatorIfMissing(tenantId, productId, newProductVersionModel.getCode(), versionNo, pkg.getCode())
        );
*/
        return newProductVersionModel;
    }

    /**
     * Compare persisted product inputs that affect the semantic meaning.
     * Generated/transient/version bookkeeping fields are deliberately ignored.
     */
    private boolean sameSemanticInputs(ProductVersionModel previous, ProductVersionModel current) {
        try {
            JsonNode previousNode = objectMapper.valueToTree(previous);
            JsonNode currentNode = objectMapper.valueToTree(current);
            for (String field : List.of(
                    "semanticDescription", "lockVersion", "celRules",
                    "versionNo", "versionStatus", "id")) {
                if (previousNode instanceof ObjectNode previousObject) previousObject.remove(field);
                if (currentNode instanceof ObjectNode currentObject) currentObject.remove(field);
            }
            return previousNode.equals(currentNode);
        } catch (IllegalArgumentException ex) {
            throw new InternalServerErrorException("Cannot compare product semantic inputs", ex);
        }
    }

    private void assertPolicyFormAllowed(Long tenantId, ProductVersionModel model) {
        String pageId = model.getPolicyFormPageId();
        if (pageId == null || pageId.isBlank()) {
            model.setPolicyFormPageId(null);
            return;
        }
        pageId = pageId.trim();
        model.setPolicyFormPageId(pageId);
        if (!policyFormService.isKnownPageId(pageId)) {
            throw new BadRequestException("Unknown policy form pageId: " + pageId);
        }
    }

    /******************** */
    private ProductVersionModel getVersion4Update( Long tenantId, Long productId, Long versionNo ) {
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(productId),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.MANAGE);

        ProductEntity product = productRepository.findById(tenantId, productId)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        if (product.getDevVersionNo() == null || !product.getDevVersionNo().equals(versionNo)) {
            throw new UnprocessableEntityException("only dev version can be updated");
        }

        ProductVersionEntity pv = productVersionRepository.findByProductIdAndVersionNo(tenantId, productId, versionNo)
                .orElseThrow(() -> new NotFoundException("Version not found"));
                ProductVersionModel productVersionModel;
        try {
            productVersionModel = objectMapper.readValue(pv.getProduct(), ProductVersionModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }
        productVersionModel.setLockVersion(pv.getLockVersion());
        productDevVarsAssembler.applyIfDev(tenantId, productVersionModel);
        clearNotNullValueRight(productVersionModel);

        return productVersionModel;
    }
    private ProductVersionModel saveVersion( Long tenantId, Long productId, Long versionNo, ProductVersionModel productVersionModel ) {
        ProductVersionEntity pv = productVersionRepository.findByProductIdAndVersionNo(tenantId, productId, versionNo)
            .orElseThrow(() -> new NotFoundException("Version not found"));

        if (productVersionModel.getLockVersion() == null) {
            productVersionModel.setLockVersion(OptimisticLockHolder.getExpected());
        }
        OptimisticLockHolder.assertCurrent(pv.getLockVersion());
        if (productVersionModel.getLockVersion() != null
                && pv.getLockVersion() != null
                && !productVersionModel.getLockVersion().equals(pv.getLockVersion())) {
            throw new ConflictException(
                    "Product version was modified by another request (lockVersion mismatch)");
        }

        assertPolicyFormAllowed(tenantId, productVersionModel);
        clearNotNullValueRight(productVersionModel);

        Long lock = productVersionModel.getLockVersion();
        productVersionModel.setLockVersion(null);
        try {
            pv.setProduct(objectMapper.writeValueAsString(productVersionModel));
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }
        // flush so @Version is incremented before we return lockVersion to the client
        ProductVersionEntity saved = productVersionRepository.saveAndFlush(pv);
        productVersionModel.setLockVersion(saved.getLockVersion() != null ? saved.getLockVersion() : lock);

        return productVersionModel;
    }


    @Transactional
    public ProductVersionModel addPackage( Long tenantId, Long productId, Long versionNo, PvPackage pkg ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        LobModel lob = lobService.getByCode(tenantId, pv.getLob());

        if (pkg.getFiles() == null) {
            pkg.setFiles(new ArrayList<>());
        }
        if (lob != null && lob.getMpFiles() != null) {
            lob.getMpFiles().forEach(f -> {
                PvFile file = new PvFile();
                file.setFileCode(f.getFileCode());
                file.setFileName(f.getFilename());
                file.setFileRenderType(PvFile.RENDER_FORM);
                pkg.getFiles().add(file);
            });
        }

        if (pv.getPackages() == null) {
            pv.setPackages(new ArrayList<>());
        }
        pv.getPackages().add(pkg);

        //CalculatorModel calculator = calculatorService.createCalculatorIfMissing(tenantId, productId, pv.getCode(), versionNo, pkg.getCode());
        //pkg.setCalculatorId(calculator.getId());

        return saveVersion(tenantId, productId, versionNo, pv);
    }

    @Transactional
    public ProductVersionModel updatePackage( Long tenantId, Long productId, Long versionNo, PvPackage pkg ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        pv.getPackages().stream().filter(p -> p.getCode().equals(pkg.getCode())).findFirst().ifPresent(p -> {
            p.setName(pkg.getName());
            p.setCalculatorId(pkg.getCalculatorId());
//            p.setCovers(pkg.getCovers());
//            p.setFiles(pkg.getFiles());
        });
        return saveVersion(tenantId, productId, versionNo, pv);
    }

    @Transactional
    public ProductVersionModel deletePackage( Long tenantId, Long productId, Long versionNo, String packageCode ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        pv.getPackages().removeIf(pkg -> pkg.getCode().equals(packageCode));

        calculatorService.deleteCalculator(tenantId, productId, versionNo, packageCode);

        return saveVersion(tenantId, productId, versionNo, pv);
    }
    
    // add update delete covers for package
    @Transactional
    public ProductVersionModel addCover( Long tenantId, Long productId, Long versionNo, String packageCode, PvCover cover ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        applyCoverNameFromLob(tenantId, pv, cover);
        pv.getPackages().stream().filter(p -> p.getCode().equals(packageCode)).findFirst().ifPresent(p -> {
            if (p.getCovers() == null) {
                p.setCovers(new ArrayList<>());
            }
            p.getCovers().add(cover);
        });
        ProductVersionModel saved = saveVersion(tenantId, productId, versionNo, pv);
        syncPackageCalculatorCover(tenantId, productId, versionNo, saved, packageCode, cover);
        return saved;
    }
    @Transactional
    public ProductVersionModel updateCover( Long tenantId, Long productId, Long versionNo, String packageCode, PvCover cover ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        applyCoverNameFromLob(tenantId, pv, cover);

        pv.getPackages().stream().filter(p -> p.getCode().equals(packageCode)).findFirst().ifPresent(p -> {
            p.getCovers().stream().filter(c -> c.getCode().equals(cover.getCode())).findFirst().ifPresent(c -> {
                c.setCode(cover.getCode());
                c.setName(cover.getName());
                c.setIsMandatory(cover.getIsMandatory());
                c.setWaitingPeriod(cover.getWaitingPeriod());
                c.setCoverageTerm(cover.getCoverageTerm());
                c.setSumInsuredMode(cover.getSumInsuredMode());
                c.setPremiumMode(cover.getPremiumMode());
                c.setDeductibleMode(cover.getDeductibleMode());
                c.setDeductibles(cover.getDeductibles());
            });
        });
        ProductVersionModel saved = saveVersion(tenantId, productId, versionNo, pv);
        PvCover stored = findPackageCover(saved, packageCode, cover.getCode());
        syncPackageCalculatorCover(tenantId, productId, versionNo, saved, packageCode, stored != null ? stored : cover);
        return saved;
    }

    /** Sets PvCover.name from LOB mpCovers.coverName by cover code (client need not send name). */
    private void applyCoverNameFromLob(Long tenantId, ProductVersionModel pv, PvCover cover) {
        if (cover == null || cover.getCode() == null || cover.getCode().isBlank()) {
            return;
        }
        String lobCode = pv != null ? pv.getLob() : null;
        if (lobCode == null || lobCode.isBlank()) {
            return;
        }
        LobModel lob = lobService.getByCode(tenantId, lobCode);
        if (lob == null || lob.getMpCovers() == null) {
            return;
        }
        lob.getMpCovers().stream()
                .filter(lc -> lc != null && cover.getCode().equals(lc.getCoverCode()))
                .map(LobCover::getCoverName)
                .filter(n -> n != null && !n.isBlank())
                .findFirst()
                .ifPresent(cover::setName);
    }
    @Transactional
    public ProductVersionModel deleteCover( Long tenantId, Long productId, Long versionNo, String packageCode, String coverCode ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        pv.getPackages().stream().filter(p -> p.getCode().equals(packageCode)).findFirst().ifPresent(p -> {
            if (p.getCovers() != null) {
                p.getCovers().removeIf(c -> c.getCode().equals(coverCode));
            }
        });
        ProductVersionModel saved = saveVersion(tenantId, productId, versionNo, pv);
        Long calculatorId = packageCalculatorId(saved, packageCode);
        if (calculatorId == null) {
            CalculatorModel calculator = calculatorService.getCalculator(tenantId, productId, versionNo, packageCode);
            calculatorId = calculator != null ? calculator.getId() : null;
        }
        if (calculatorId != null) {
            calculatorService.removeCoverVars(tenantId, calculatorId, coverCode);
        }
        return saved;
    }

    private void syncPackageCalculatorCover(
            Long tenantId, Long productId, Long versionNo, ProductVersionModel product, String packageCode, PvCover cover) {
        if (cover == null) {
            return;
        }
        Long calculatorId = packageCalculatorId(product, packageCode);
        if (calculatorId == null) {
            CalculatorModel calculator = calculatorService.getCalculator(tenantId, productId, versionNo, packageCode);
            calculatorId = calculator != null ? calculator.getId() : null;
        }
        if (calculatorId != null) {
            calculatorService.syncCoverVars(tenantId, calculatorId, cover);
        }
    }

    private static Long packageCalculatorId(ProductVersionModel product, String packageCode) {
        if (product == null || product.getPackages() == null || packageCode == null) {
            return null;
        }
        return product.getPackages().stream()
                .filter(p -> p != null && packageCode.equals(p.getCode()))
                .map(PvPackage::getCalculatorId)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static PvCover findPackageCover(ProductVersionModel product, String packageCode, String coverCode) {
        if (product == null || product.getPackages() == null) {
            return null;
        }
        return product.getPackages().stream()
                .filter(p -> p != null && packageCode.equals(p.getCode()) && p.getCovers() != null)
                .flatMap(p -> p.getCovers().stream())
                .filter(c -> c != null && coverCode.equals(c.getCode()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Internal: cascade from schema/LOB. Not exposed on ProductController.
     * {@code REQUIRES_NEW} — чтобы «var already exists» / skip не помечали rollback-only
     * транзакцию {@code SchemaService.addAttribute}.
     */
    @org.springframework.transaction.annotation.Transactional(propagation = Propagation.REQUIRES_NEW)
    public ProductVersionModel addVar( Long tenantId, Long productId, Long versionNo, PvVar var ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        String code = var != null ? var.getVarCode() : null;
        if (code != null && pv.getVars() != null
                && pv.getVars().stream().anyMatch(v -> v != null && code.equals(v.getVarCode()))) {
            throw new BadRequestException("Var with code " + code + " already exists");
        }
        if (pv.getVars() == null) {
            pv.setVars(new ArrayList<>());
        }
        pv.getVars().add(var);
        return saveVersion(tenantId, productId, versionNo, pv);
    }
    @Transactional
    public ProductVersionModel updateVar( Long tenantId, Long productId, Long versionNo, PvVar var ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        pv.getVars().stream().filter(v -> v.getVarCode().equals(var.getVarCode())).findFirst().ifPresent(v -> {
            
      //      v.setVarName(var.getVarName());
      //      v.setVarPath(var.getVarPath());
      //      v.setVarType(var.getVarType());
      //      v.setVarDataType(var.getVarDataType());
            v.setVarValue(var.getVarValue());
            v.setVarList(var.getVarList());
            v.setFormat(normalizeVarFormat(var != null ? var.getFormat() : null));
            v.setExample(normalizeVarExample(var != null ? var.getExample() : null));
      //      v.setVarCdm(var.getVarCdm());
      //      v.setVarNr(var.getVarNr());
      //      v.setIsSystem(var.getIsSystem());
            v.setIsDeleted(var.getIsDeleted());
            v.setIsTarifFactor(var.getIsTarifFactor());
            v.setIsOptional(var.getIsOptional());
      //      v.setName(var.getName());
        });
        addValidatorInList(pv, var);
        addValidatorNotNullSave(pv, var);
        addValidatorNotNullQuote(pv, var);
        return saveVersion(tenantId, productId, versionNo, pv);
    }
    @Transactional
    public ProductVersionModel deleteVar( Long tenantId, Long productId, Long versionNo, String varCode ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        pv.getVars().stream().filter(v -> v.getVarCode().equals(varCode)).findFirst().ifPresent(v -> {
            v.setIsDeleted(true);
        });
        return saveVersion(tenantId, productId, versionNo, pv);
    }

    // CRUD for validator
    @Transactional
    public ProductVersionModel addValidator( Long tenantId, Long productId, Long versionNo, ValidatorRule validator ) {
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        clearNotNullValueRight(validator);
        if (validator.getValidatorType().equals("QUOTE")) {
            pv.getQuoteValidator().add(validator);
        } else if (validator.getValidatorType().equals("SAVE")) {
            pv.getSaveValidator().add(validator);
        } else {
            throw new BadRequestException("Invalid validator type: " + validator.getValidatorType());
        }
        return saveVersion(tenantId, productId, versionNo, pv);
    }
    @Transactional
    public ProductVersionModel updateValidator( Long tenantId, Long productId, Long versionNo, ValidatorRule validator ) {
        if (!validator.isUpdatable()) {
            throw new BadRequestException("Validator is not updatable");
        }
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        if (validator.getValidatorType().equals("QUOTE")) {
            pv.getQuoteValidator().stream().filter(v -> v.getLineNr().equals(validator.getLineNr())).findFirst().ifPresent(v -> {
                v.setLineNr(validator.getLineNr());
            });
        } else if (validator.getValidatorType().equals("SAVE")) {
            pv.getSaveValidator().stream().filter(v -> v.getLineNr().equals(validator.getLineNr())).findFirst().ifPresent(v -> {
                v.setLineNr(validator.getLineNr());
            });
        } else {
            throw new BadRequestException("Invalid validator type: " + validator.getValidatorType());
        }
        return saveVersion(tenantId, productId, versionNo, pv);
    }
    @Transactional
    public ProductVersionModel deleteValidator( Long tenantId, Long productId, Long versionNo, ValidatorRule validator ) {
        if (!validator.isUpdatable()) {
            throw new BadRequestException("Validator is not updatable");
        }
        ProductVersionModel pv = getVersion4Update(tenantId, productId, versionNo);
        if (validator.getValidatorType().equals("QUOTE")) {
            pv.getQuoteValidator().removeIf(v -> v.getLineNr().equals(validator.getLineNr()));
        } else if (validator.getValidatorType().equals("SAVE")) {
            pv.getSaveValidator().removeIf(v -> v.getLineNr().equals(validator.getLineNr()));
        } else {
            throw new BadRequestException("Invalid validator type: " + validator.getValidatorType());
        }
        return saveVersion(tenantId, productId, versionNo, pv);
    }
    /******************** */
    private void addValidatorInList(ProductVersionModel pv, PvVar var) {
        
        List<ValidatorRule> validatorRules = pv.getQuoteValidator();
        List<ValidatorRule> saveValidatorRules = pv.getSaveValidator();

        if (var.getVarList() != null  && !var.getVarList().isEmpty()) {

            saveValidatorRules.removeIf(v -> v.getKeyLeft().equals(var.getVarCode()) && v.getRuleType().equals("IN_LIST") && !v.isUpdatable());

            if (var.getVarValue() != null && !var.getVarValue().isEmpty()) {
                int nr = pv.getSaveValidator().stream()
                    .map(ValidatorRule::getLineNr)
                    .filter(lineNr -> lineNr != null)
                    .max(Integer::compareTo)
                    .orElse(0) + 1;

                ValidatorRule vr = new ValidatorRule();
                vr.setLineNr(nr);
                vr.setKeyLeft(var.getVarCode());
                vr.setRuleType("IN_LIST");
                vr.setValueRight(var.getVarValue());
                vr.setKeyRightCustomValue(true);
                vr.setUpdatable(false);
                vr.setValidatorType("SAVE");
                vr.setErrorText("Допустимые значения для поля " + displayName(var) + " - " + var.getVarValue());
                saveValidatorRules.add(vr);
            }
        }
    }
    private void addValidatorNotNullSave(ProductVersionModel pv, PvVar var) {
        
        List<ValidatorRule> saveValidatorRules = pv.getSaveValidator();

            saveValidatorRules.removeIf(v -> v.getKeyLeft().equals(var.getVarCode()) && v.getRuleType().equals("NOT_NULL") && !v.isUpdatable());

            if (!var.getIsOptional()) {
                int nr = pv.getSaveValidator().stream()
                    .map(ValidatorRule::getLineNr)
                    .filter(lineNr -> lineNr != null)
                    .max(Integer::compareTo)
                    .orElse(0) + 1;

                ValidatorRule vr = new ValidatorRule();
                vr.setLineNr(nr);
                vr.setKeyLeft(var.getVarCode());
                vr.setRuleType("NOT_NULL");
                vr.setKeyRightCustomValue(true);
                vr.setUpdatable(false);
                vr.setValidatorType("SAVE");
                vr.setErrorText("Поле " + displayName(var) + " должно быть заполнено");
                saveValidatorRules.add(vr);
            }
    }
    private void addValidatorNotNullQuote(ProductVersionModel pv, PvVar var) {
        
        List<ValidatorRule> validatorRules = pv.getQuoteValidator();
        validatorRules.removeIf(v -> v.getKeyLeft().equals(var.getVarCode()) && v.getRuleType().equals("NOT_NULL") && !v.isUpdatable());
        if (var.getIsTarifFactor()) {
            int nr = pv.getQuoteValidator().stream()
                .map(ValidatorRule::getLineNr)
                .filter(lineNr -> lineNr != null)
                .max(Integer::compareTo)
                .orElse(0) + 1;

                ValidatorRule vr = new ValidatorRule();
                vr.setLineNr(nr);
                vr.setKeyLeft(var.getVarCode());
                vr.setRuleType("NOT_NULL");
                vr.setKeyRightCustomValue(true);
                vr.setUpdatable(false);
                vr.setValidatorType("QUOTE");
                vr.setErrorText("Поле " + displayName(var) + " должно быть заполнено");
                validatorRules.add(vr);
            }
    }

    private static void clearNotNullValueRight(ProductVersionModel pv) {
        if (pv == null) {
            return;
        }
        clearNotNullValueRight(pv.getQuoteValidator());
        clearNotNullValueRight(pv.getSaveValidator());
    }

    private static void clearNotNullValueRight(List<ValidatorRule> rules) {
        if (rules == null) {
            return;
        }
        for (ValidatorRule rule : rules) {
            clearNotNullValueRight(rule);
        }
    }

    private static void clearNotNullValueRight(ValidatorRule rule) {
        if (rule != null && "NOT_NULL".equals(rule.getRuleType())) {
            rule.setValueRight(null);
        }
    }

    private static String displayName(PvVar var) {
        if (var.getVarName() != null && !var.getVarName().isBlank()) {
            return var.getVarName();
        }
        if (var.getName() != null && !var.getName().isBlank()) {
            return var.getName();
        }
        return var.getVarCode();
    }
    /******************** */
    @Override
    public void softDeleteProduct(Long tenantId, Long id) {
        
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(id),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.MANAGE);

        ProductEntity product = productRepository.findById(tenantId, id)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        product.setRecordStatus(RecordStatus.SUSPENDED.getValue());
        productRepository.save(product);
        ruleManagementService.suspendForProduct(tenantId, product.getCode());
    }

    @Override
    @Transactional
    public void deleteVersion(Long tenantId, Long id, Long versionNo) {
        
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(id),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.MANAGE);

        ProductEntity product = productRepository.findById(tenantId, id)
                .orElseThrow(() -> new NotFoundException("Product not found"));
        if (product.getDevVersionNo() == null || !product.getDevVersionNo().equals(versionNo)) {
            throw new UnprocessableEntityException("only dev version can be deleted");
        }
        ProductVersionEntity pvEntity = productVersionRepository.findByProductIdAndVersionNo(tenantId, id, versionNo)
                .orElseThrow(() -> new NotFoundException("Version not found"));
        OptimisticLockHolder.assertCurrent(pvEntity.getLockVersion());
        ProductVersionModel pvModel;
        try {
            pvModel = objectMapper.readValue(pvEntity.getProduct(), ProductVersionModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }
        if (pvModel.getPackages() != null) {
            for (PvPackage pkg : pvModel.getPackages()) {
                if (pkg.getCode() != null) {
                    calculatorService.deleteCalculator(tenantId, id, versionNo, pkg.getCode());
                }
            }
        }
        int deleted = productVersionRepository.deleteByProductIdAndVersionNo(tenantId, id, versionNo);
        if (deleted == 0) {
            throw new NotFoundException("Version not found");
        }
        product.setDevVersionNo(null);
        Long pv = product.getProdVersionNo();
        if (pv == null) {
            // это первая версия, ни разу не була в проде. 
            productRepository.delete(product);
        } else {
//        product.setProdVersionNo(pv == null ? null : Math.max(0, pv));
            productRepository.save(product);
        }
    }


    @Override
    public String getJsonExampleQuote(Long tenantId, Long id, Long versionNo) {
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(id),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.VIEW);

        ProductVersionModel productVersionModel = getVersion(tenantId, id, versionNo);

        Map<String, String> varValues = buildExampleVarValuesByPath(productVersionModel, true);
        String json = schemaService.getAttributesMetadataJson(
                getCurrentUser().getTenantId(),
                SchemaService.INSURANCE_CONTRACT,
                varValues);
        return enrichExampleRequest(json, productVersionModel);

    }

    @Override
    public String getJsonExampleSave(Long tenantId, Long id, Long versionNo) {

        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            String.valueOf(id),  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.VIEW);

        ProductVersionModel productVersionModel = getVersion(tenantId, id, versionNo);

        Map<String, String> varValues = buildExampleVarValuesByPath(productVersionModel, false);
        String json = schemaService.getAttributesMetadataJson(
                getCurrentUser().getTenantId(),
                SchemaService.INSURANCE_CONTRACT,
                varValues);
        return enrichExampleRequest(json, productVersionModel);
    }

    /**
     * Карта для metadata JSON: ключ = нормализованный JsonPath ({@link PvVar#getVarPath()}), не {@code varCode}.
     * Quote и policy: {@code productCode} и {@code packageCode} всегда.
     * Остальные только {@code IN}, {@code isDeleted = false}.
     * Quote: {@code isTarifFactor = true}.
     * Policy: {@code isTarifFactor = true} или {@code isOptional = false}.
     * У справочника ({@code varList}) значение — {@code varValue}, иначе {@code example}.
     */
    private Map<String, String> buildExampleVarValuesByPath(
            ProductVersionModel productVersionModel, boolean quoteOnly) {
        Map<String, String> varValues = new HashMap<>();
        List<PvVar> vars = productVersionModel.getVars();
        if (vars != null) {
            for (PvVar var : vars) {
                if (var == null || var.getIsDeleted()) {
                    continue;
                }
                if (!"IN".equalsIgnoreCase(var.getVarType() != null ? var.getVarType().trim() : "")) {
                    continue;
                }
                if (quoteOnly) {
                    if (!var.getIsTarifFactor()) {
                        continue;
                    }
                } else if (!var.getIsTarifFactor() && var.getIsOptional()) {
                    continue;
                }
                String value = hasDictionary(var) ? var.getVarValue() : var.getExample();
                putExamplePathValue(varValues, var.getVarPath(), value);
            }
        }

        putExamplePathValue(varValues, "productCode", productVersionModel.getCode());
        putExamplePathValue(varValues, "insuredObjects[0].packageCode", firstPackageCode(productVersionModel));
        return varValues;
    }

    /**
     * Дополняет пример quote/policy: {@code isPrimary=true} у identifiers/addresses
     * и поля срока по настройкам waitingPeriod / policyTerm.
     */
    private String enrichExampleRequest(String json, ProductVersionModel product) {
        try {
            JsonNode root = objectMapper.readTree(json);
            if (!(root instanceof ObjectNode document)) {
                return json;
            }
            markPrimaryObjects(document);

            ZoneId zone = ZoneId.systemDefault();
            ZonedDateTime now = ZonedDateTime.now(zone);
            PeriodRule waiting = product != null ? product.getWaitingPeriod() : null;
            PeriodRule term = product != null ? product.getPolicyTerm() : null;
            ZonedDateTime startDate = resolveExampleStartDate(waiting, now);

            String waitingType = waiting != null && waiting.getValidatorType() != null
                    ? waiting.getValidatorType().trim().toUpperCase()
                    : "";
            if ("LIST".equals(waitingType)) {
                String value = firstListValue(waiting.getValidatorValue());
                if (value != null) {
                    document.put("waitingPeriod", value);
                }
            } else if ("RANGE".equals(waitingType)) {
                startDate = ceilToNextDate(startDate);
                document.put("startDate", formatExampleDateTime(startDate));
            } else if ("NEXT_MONTH".equals(waitingType)) {
                document.put("startDate", formatExampleDateTime(startDate));
            }

            String termType = term != null && term.getValidatorType() != null
                    ? term.getValidatorType().trim().toUpperCase()
                    : "";
            if ("LIST".equals(termType)) {
                String value = firstListValue(term.getValidatorValue());
                if (value != null) {
                    document.put("policyTerm", value);
                }
            } else if ("RANGE".equals(termType)) {
                String left = rangeLeft(term.getValidatorValue());
                ZonedDateTime endDate = left != null ? plusPeriod(startDate, left) : startDate;
                document.put("endDate", formatExampleDateTime(ceilToNextDate(endDate)));
            }

            return objectMapper.writeValueAsString(document);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error enriching example request JSON", e);
        }
    }

    private static void markPrimaryObjects(JsonNode node) {
        if (node == null) {
            return;
        }
        if (node instanceof ObjectNode obj) {
            Iterator<Map.Entry<String, JsonNode>> fields = obj.fields();
            List<Map.Entry<String, JsonNode>> entries = new ArrayList<>();
            fields.forEachRemaining(entries::add);
            for (Map.Entry<String, JsonNode> entry : entries) {
                JsonNode child = entry.getValue();
                if (("identifiers".equals(entry.getKey()) || "addresses".equals(entry.getKey()))
                        && child instanceof ArrayNode arr) {
                    for (JsonNode item : arr) {
                        if (item instanceof ObjectNode itemObj) {
                            itemObj.put("isPrimary", true);
                        }
                    }
                }
                markPrimaryObjects(child);
            }
        } else if (node instanceof ArrayNode arr) {
            for (JsonNode item : arr) {
                markPrimaryObjects(item);
            }
        }
    }

    private static ZonedDateTime resolveExampleStartDate(PeriodRule waiting, ZonedDateTime now) {
        if (waiting == null || waiting.getValidatorType() == null) {
            return now;
        }
        String type = waiting.getValidatorType().trim().toUpperCase();
        if ("NEXT_MONTH".equals(type)) {
            return now.plusMonths(1).withDayOfMonth(1).toLocalDate().atStartOfDay(now.getZone());
        }
        if ("RANGE".equals(type)) {
            String left = rangeLeft(waiting.getValidatorValue());
            return left != null ? plusPeriod(now, left) : now;
        }
        if ("LIST".equals(type)) {
            String first = firstListValue(waiting.getValidatorValue());
            return first != null ? plusPeriod(now, first) : now;
        }
        return now;
    }

    private static String firstListValue(String validatorValue) {
        if (validatorValue == null || validatorValue.isBlank()) {
            return null;
        }
        for (String part : validatorValue.split(",")) {
            String t = part.trim();
            if (!t.isEmpty()) {
                return t;
            }
        }
        return null;
    }

    private static String rangeLeft(String validatorValue) {
        if (validatorValue == null || validatorValue.isBlank()) {
            return null;
        }
        String[] parts = validatorValue.split("-", 2);
        String left = parts[0] != null ? parts[0].trim() : "";
        return left.isEmpty() ? null : left;
    }

    private static ZonedDateTime plusPeriod(ZonedDateTime date, String period) {
        try {
            TemporalAmount amount = period.contains("T") ? Duration.parse(period) : Period.parse(period);
            return date.plus(amount);
        } catch (Exception e) {
            return date;
        }
    }

    /**
     * Округляет дату вверх до следующей календарной даты: время после полуночи
     * переносится на 00:00 следующего дня.
     */
    private static ZonedDateTime ceilToNextDate(ZonedDateTime value) {
        if (value == null) {
            return null;
        }
        if (value.toLocalTime().equals(LocalTime.MIDNIGHT)) {
            return value;
        }
        return value.toLocalDate().plusDays(1).atStartOfDay(value.getZone());
    }

    private static String formatExampleDateTime(ZonedDateTime value) {
        return value.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static String firstPackageCode(ProductVersionModel model) {
        if (model.getPackages() != null) {
            for (PvPackage pkg : model.getPackages()) {
                if (pkg != null && pkg.getCode() != null && !pkg.getCode().isBlank()) {
                    return pkg.getCode().trim();
                }
            }
        }
        return "0";
    }

    private static boolean hasDictionary(PvVar var) {
        return var.getVarList() != null && !var.getVarList().isBlank();
    }

    private static void putExamplePathValue(Map<String, String> map, String varPath, String value) {
        if (varPath == null || varPath.isBlank()) {
            return;
        }
        String key = normalizeExamplePath(varPath);
        if (key.isEmpty()) {
            return;
        }
        map.put(key, value != null ? value : "");
    }

    /** Same normalization as schema metadata skeleton paths ({@code $.} strip, filters → [0]). */
    private static String normalizeExamplePath(String varPath) {
        String s = varPath.trim();
        if (s.isEmpty() || "*".equals(s) || "null".equalsIgnoreCase(s)) {
            return "";
        }
        if (s.startsWith("$.")) {
            s = s.substring(2);
        } else if (s.startsWith("$")) {
            s = s.substring(1);
            if (s.startsWith(".")) {
                s = s.substring(1);
            }
        }
        s = s.replaceAll("\\[\\?\\([^\\]]*\\)\\]", "[0]");
        s = s.replace("[*]", "[0]");
        s = s.replace("[]", "[0]");
        return s.trim();
    }

    @Override
    public ProductDocumentationDto generateDocumentation(Long tenantId, Long productId, Long versionNo) {
        ProductVersionModel productVersionModel = getVersion(tenantId, productId, versionNo);
        String quoteExample = getJsonExampleQuote(tenantId, productId, versionNo);
        String saveExample = getJsonExampleSave(tenantId, productId, versionNo);
        ProductDocumentationDto dto = new ProductDocumentationDto();
        dto.setProductId(productId);
        dto.setVersionNo(versionNo);
        dto.setMarkdown(productDocumentationGenerator.generate(
                productVersionModel, tenantId, quoteExample, saveExample));
        return dto;
    }

    @Override
    public ProductVersionModel getProduct(Long tenantId, Long id, boolean forDev) {
        authService.check(
            getCurrentUser(),
            ResourceType.PRODUCT,
            String.valueOf(id),
            tenantId,
            Action.VIEW);

        ProductVersionModel model = productServiceCRUD.getProduct(tenantId, id, forDev);
        attachCelRules(model, tenantId);
        return model;
    }

    private static String normalizeVarFormat(String format) {
        if (format == null || format.isBlank()) {
            return null;
        }
        String value = format.trim();
        if (value.length() > 100) {
            throw new BadRequestException("format max length is 100");
        }
        return value;
    }

    private static String normalizeVarExample(String example) {
        if (example == null || example.isBlank()) {
            return null;
        }
        String value = example.trim();
        if (value.length() > 100) {
            throw new BadRequestException("example max length is 100");
        }
        return value;
    }

    /**
     * {@code product.vars = lob.mpVars} + overlay {@code isDeleted}/{@code varValue}/{@code isTarifFactor}
     * from current product vars (by varCode).
     * {@code isSystem} from LOB baseline on rematerialize/create (not rewritten on product save).
     * For {@code TEXT}, {@code varValue} always comes from LOB (product overlay does not override it).
     */
    static List<PvVar> mergeLobVarsWithProductOverlay(List<LobVar> lobVars, List<PvVar> currentProductVars) {
        Map<String, PvVar> overlayByCode = new LinkedHashMap<>();
        if (currentProductVars != null) {
            for (PvVar var : currentProductVars) {
                if (var != null && var.getVarCode() != null && !var.getVarCode().isBlank()) {
                    overlayByCode.put(var.getVarCode(), var);
                }
            }
        }
        List<PvVar> merged = new ArrayList<>();
        if (lobVars == null) {
            return merged;
        }
        for (LobVar lobVar : lobVars) {
            if (lobVar == null || lobVar.getVarCode() == null || lobVar.getVarCode().isBlank()) {
                continue;
            }
            PvVar pvVar = new PvVar(lobVar);
            // isSystem / baseline isDeleted from LOB (PvVar(LobVar)); overlay is product-owned only.
            pvVar.setIsSystem(lobVar.getIsSystem());
            pvVar.setIsDeleted(lobVar.getIsDeleted());
            pvVar.setVarValue(lobVar.getVarValue() != null ? lobVar.getVarValue() : "");
            pvVar.setIsTarifFactor(false);
            boolean textFromLob = "TEXT".equals(lobVar.getVarType());
            PvVar overlay = overlayByCode.get(lobVar.getVarCode());
            if (overlay != null) {
                pvVar.setIsDeleted(overlay.getIsDeleted());
                if (!textFromLob) {
                    pvVar.setVarValue(overlay.getVarValue() != null ? overlay.getVarValue() : "");
                }
                pvVar.setIsTarifFactor(overlay.getIsTarifFactor());
                if (overlay.getVarList() != null) {
                    pvVar.setVarList(overlay.getVarList());
                }
                if (overlay.getFormat() != null) {
                    pvVar.setFormat(overlay.getFormat());
                }
                if (overlay.getExample() != null) {
                    pvVar.setExample(overlay.getExample());
                }
                pvVar.setIsOptional(overlay.getIsOptional());
            }
            merged.add(pvVar);
        }
        return merged;
    }

    @Override
    @Transactional
    public void rematerializeDevProductsForLob(Long tenantId, String lobCode) {
        if (lobCode == null || lobCode.isBlank()) {
            return;
        }
        LobModel lob = lobService.getByCode(tenantId, lobCode);
        if (lob == null || lob.getMpVars() == null) {
            log.warn("rematerializeDevProductsForLob: LOB not found or empty vars: {}", lobCode);
            return;
        }
        List<ProductEntity> products = productRepository.findActiveByTidAndLobWithDevVersion(tenantId, lobCode);
        for (ProductEntity product : products) {
            Long versionNo = product.getDevVersionNo();
            if (versionNo == null) {
                continue;
            }
            try {
                rematerializeOneDevProduct(tenantId, product.getId(), versionNo, lob.getMpVars());
            } catch (RuntimeException ex) {
                log.warn(
                        "Skip rematerialize productId={}, versionNo={}, lob={}: {}",
                        product.getId(),
                        versionNo,
                        lobCode,
                        ex.getMessage());
            }
        }
    }

    private void rematerializeOneDevProduct(
            Long tenantId, Long productId, Long versionNo, List<LobVar> lobVars) {
        ProductVersionEntity pv = productVersionRepository
                .findByProductIdAndVersionNo(tenantId, productId, versionNo)
                .orElse(null);
        if (pv == null) {
            return;
        }
        ProductVersionModel model;
        try {
            model = objectMapper.readValue(pv.getProduct(), ProductVersionModel.class);
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }
        model.setVars(mergeLobVarsWithProductOverlay(lobVars, model.getVars()));
        Long lock = model.getLockVersion();
        model.setLockVersion(null);
        try {
            pv.setProduct(objectMapper.writeValueAsString(model));
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error writing product version model to JSON", e);
        }
        if (lock != null) {
            model.setLockVersion(lock);
        }
        productVersionRepository.save(pv);
    }

    private void attachCelRules(ProductVersionModel model, Long tenantId) {
        if (model == null) {
            return;
        }
        String tenantCode = getCurrentUser().getTenantCode();
        model.setCelRules(ruleManagementService.listForProduct(
                tenantId,
                tenantCode,
                model.getCode(),
                model.getLob()));
    }

    //get product by code and recordStatus = ACTIVE
    @Override
    public ProductVersionModel getProductByCode(Long tenantId, String code, boolean forDev) {
//        checkProductAccess(Action.VIEW, code);

            /* 
    AuthenticatedUser user,
    Long productId,
    AuthZ.Action action
authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            code,  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.VIEW);
*/
        log.info("Finging product by code {}, forDev - {}", code, forDev);

        var entity = productRepository.findByCode(tenantId, code)
                .orElseThrow(() -> new NotFoundException("Product not found"));

        authService.checkProductAction(
            getCurrentUser(),                    
            entity.getId(),
            Action.VIEW);
        
        var versionNo = forDev ? entity.getDevVersionNo() : entity.getProdVersionNo();

        if (versionNo == null) {
            throw new UnprocessableEntityException("Нет подходящей версии продукта для расчета");
        }
        var pv = productVersionRepository.findByProductIdAndVersionNo(tenantId, entity.getId(), versionNo)
                .orElseThrow();
        try {
            ProductVersionModel model = objectMapper.readValue(pv.getProduct(), ProductVersionModel.class);
            model.setInsCompanyId(entity.getInsCompanyId());
            model.setLockVersion(pv.getLockVersion());
            productDevVarsAssembler.applyIfDev(tenantId, model);
            return model;
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }
    }

    @Override
    public ProductVersionModel getProductByCodeAndVersionNo(Long tenantId, String code, Long versionNo) {
        
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            code,  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.VIEW);

        log.info("Finging product by code {}, versionNo - {}", code, versionNo);

        var entity = productRepository.findByCode(tenantId, code)
                .orElseThrow(() -> new NotFoundException("Product not found"));

        var pv = productVersionRepository.findByProductIdAndVersionNo(tenantId, entity.getId(), versionNo)
                .orElseThrow();
        try {
            ProductVersionModel model = objectMapper.readValue(pv.getProduct(), ProductVersionModel.class);
            model.setInsCompanyId(entity.getInsCompanyId());
            model.setLockVersion(pv.getLockVersion());
            productDevVarsAssembler.applyIfDev(tenantId, model);
            return model;
        } catch (JsonProcessingException e) {
            throw new InternalServerErrorException("Error reading product version model from JSON", e);
        }
    }

    @Override
    public List<Product> getProductByAccountId(Long tenantId, String accountId) {
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            accountId,  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.VIEW);
        var productId = productRepository.findProductIdEntityByAccountId(Long.parseLong(accountId));
        return productRepository.findAllById(productId).stream()
                .filter(p -> tenantId.equals(p.getTId()))
                .map(productMapper::toDto).toList();
    }

    @Override
    public List<PvVar> getPvVars(Long tenantId) {
        // Only check that user is authenticated, no authorization check
        authService.check(
            getCurrentUser(), 
            ResourceType.PRODUCT, 
            null,  // productVersionModel.getId().toString(),   // resourceId - list all
            tenantId,   // resourceAccountId - list all
            Action.VIEW);

        List<AttributeDefEntity> metadata = attributeDefRepository.findByTenantAndModelCode(tenantId, "box1");

        return metadata.stream()
                .map(this::mapMetadataToVar)
                .collect(Collectors.toList());
    }

    private PvVar mapMetadataToVar(AttributeDefEntity entity) {
        PvVar pvVar = new PvVar();
        pvVar.setVarCode(entity.getVarCode());
        pvVar.setVarName(entity.getVarName());
        pvVar.setVarPath(entity.getVarPath());
        pvVar.setVarType(entity.getVarType());
        pvVar.setVarValue(entity.getVarValue());
        pvVar.setVarNr(entity.getVarOrd() != null ? entity.getVarOrd().toString() : "0");
        
        pvVar.setVarDataType(VarDataType.parse(entity.getVarDataType()));
        
        return pvVar;
    }

    private static NumberGeneratorDescription createNumberGeneratorDescription(ProductVersionModel productVersionModel) {
        NumberGeneratorDescription numberGeneratorDescription = new NumberGeneratorDescription();
        numberGeneratorDescription.setId(productVersionModel.getId());
        numberGeneratorDescription.setMask(productVersionModel.getNumberGeneratorDescription().getMask());
        numberGeneratorDescription.setMaxValue(productVersionModel.getNumberGeneratorDescription().getMaxValue());
//        numberGeneratorDescription.setProductCode(productVersionModel.getCode());
        numberGeneratorDescription.setResetPolicy(productVersionModel.getNumberGeneratorDescription().getResetPolicy());
        return numberGeneratorDescription;
    }
}
