package ru.pt.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.ForbiddenException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.exception.UnprocessableEntityException;
import ru.pt.api.dto.product.LobCover;
import ru.pt.api.dto.product.LobExtensionAttributeRequest;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.auth.AuthZ;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.product.ProductService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.product.entity.LobEntity;
import ru.pt.product.entity.ProductEntity;
import ru.pt.product.repository.LobRepository;
import ru.pt.product.repository.ProductRepository;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.schema.AttributeDefaultState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import ru.pt.api.dto.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import ru.pt.api.dto.refs.RecordStatus;

@Component
@RequiredArgsConstructor
public class LobServiceImpl implements LobService {

    private final Logger log = LoggerFactory.getLogger(LobServiceImpl.class);

    private final LobRepository lobRepository;
    private final ProductRepository productRepository;
    /** Без цикла с {@link ProductServiceImpl} (он зависит от LobService). */
    private final ObjectProvider<ProductService> productService;
    private final ObjectMapper objectMapper;
    private final SecurityContextHelper securityContextHelper;
    private final AuthorizationService authService;
    private final SchemaService schemaService;
    /**
     * Get current authenticated user from security context
     * @return AuthenticatedUser representing the current user
     * @throws ru.pt.api.dto.exception.UnauthorizedException if user is not authenticated
     */
    protected AuthenticatedUser getCurrentUser() {
        return securityContextHelper.getAuthenticatedUser()
                .orElseThrow(() -> new UnauthorizedException("Unable to get current user from context"));
    }

 

    @Override
    public List<LobModel> listActiveSummaries(Long tenantId) {
        authService.check(getCurrentUser(), AuthZ.ResourceType.LOB, null, tenantId, AuthZ.Action.LIST);

        return lobRepository.listActiveSummaries(tenantId).stream()
                .map(row -> {
                    LobModel m = new LobModel();
                    m.setId(((Number) row[0]).longValue());
                    m.setMpCode((String) row[1]);
                    m.setMpName((String) row[2]);
                    return m;
                })
                .collect(Collectors.toList());
    }

    @Override
    public LobModel getByCode(Long tenantId, String code) {

        LobEntity lob = lobRepository.findByCode(tenantId, code).orElse(null);
        if (lob == null) {
            return null;
        }
        return getById(tenantId, lob.getId());
    }

    @Override
    public LobModel getById(Long tenantId, Long id) {
        authService.check(getCurrentUser(), AuthZ.ResourceType.LOB, String.valueOf(id), tenantId, AuthZ.Action.VIEW);

        LobEntity lob = lobRepository.findById(tenantId, id).orElse(null);
        if (lob == null) {
            return null;
        }
        try {
            return objectMapper.readValue(lob.getLob(), LobModel.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    @Transactional
    @Override
    public LobModel create(Long tenantId, LobModel payload) {
        authService.check(getCurrentUser(), AuthZ.ResourceType.LOB, null, tenantId, AuthZ.Action.MANAGE);

        String mpCode = payload.getMpCode();
        if (getByCode(tenantId, mpCode) != null) {
            // проверка на дуюль кода
            throw new BadRequestException("Продукт с кодом " + mpCode + " уже существует");
        }

        String mpName = payload.getMpName();
        if (mpCode == null || mpCode.trim().isEmpty()) {
            throw new BadRequestException("mpCode must not be empty");
        }
        if (mpName == null || mpName.trim().isEmpty()) {
            throw new BadRequestException("mpName must not be empty");
        }

        if (payload.getMpVars() != null) {
            Set<String> varCodes = new HashSet<>();
            for (var var : payload.getMpVars()) {
                if (!varCodes.add(var.getVarCode())) {
                    throw new BadRequestException("Duplicate varCode found: " + var.getVarCode());
                }
            }
        }

        if (payload.getMpCovers() != null) {
            Set<String> coverCodes = new HashSet<>();
            for (var cover : payload.getMpCovers()) {
                if (!coverCodes.add(cover.getCoverCode())) {
                    throw new BadRequestException("Duplicate coverCode found: " + cover.getCoverCode());
                }
            }
        }

        long nextId = lobRepository.nextLobId();
        payload.setId(nextId);

        //payload = syncCoversVars(payload);
        // проблема при импорте продукта с другой БД не совпадают id и иззза этого не работают некоторые фичи.
        // поэтому при создании лоба берем модель документа из справочника и по varCode удаляем ненужное
        List<LobVar> schemaLob = schemaService.getAttributes( tenantId, SchemaService.INSURANCE_CONTRACT);
        if (schemaLob == null) {
            throw new UnprocessableEntityException("Schema LOB not found", "SCHEMA", "NOT_FOUND", "schemaLob");
        }

        Map<String, LobVar> schemaVarMap = new HashMap<>();
        for (LobVar schemaVar : schemaLob) {
            schemaVarMap.put(schemaVar.getVarCode(), schemaVar);
        }
        for (LobVar payloadVar : payload.getMpVars()) {
            LobVar schemaVar = schemaVarMap.get(payloadVar.getVarCode());
            if (schemaVar != null) {
                payloadVar.setId(schemaVar.getId());
                payloadVar.setParent_id(schemaVar.getParent_id());
                payloadVar.setIsSystem(schemaVar.getIsSystem());
                payloadVar.setDefaultState(schemaVar.getDefaultState());
                // DISABLED в схеме → в LOB isDeleted
                if (AttributeDefaultState.isDisabled(schemaVar.getDefaultState())) {
                    payloadVar.setIsDeleted(true);
                }
            } else {
                payloadVar.setIsDeleted(true);
            }
        }


        Set<String> payloadVarCodes = new HashSet<>();
        for (LobVar payloadVar : payload.getMpVars()) {
            if (!payloadVar.getIsDeleted()) {
                payloadVarCodes.add(payloadVar.getVarCode());
            }
        }

        Set<String> schemaVarCodes = new HashSet<>();
        for (LobVar schemaVar : schemaLob) {
            schemaVarCodes.add(schemaVar.getVarCode());
        }

        for (LobVar schemaVar : schemaLob) {
            if (!payloadVarCodes.contains(schemaVar.getVarCode())
                    || AttributeDefaultState.isDisabled(schemaVar.getDefaultState())) {
                schemaVar.setIsDeleted(true);
            }
        }

        // добавить в новый массив текстовые переменные из старого
        for ( LobVar mpVar : payload.getMpVars()) {
            if ( "TEXT".equals(mpVar.getVarType()) && !schemaVarCodes.contains(mpVar.getVarCode()) ) {
                schemaLob.add(mpVar);
            }
        }

        payload.setMpVars(schemaLob);

        LobEntity lob = new LobEntity();
        lob.setId(nextId);
        lob.setTid(tenantId);
        lob.setCode(payload.getMpCode());
        lob.setName(payload.getMpName());
        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        lob.setLob(payloadJson);

        try {
            return objectMapper.readValue(lobRepository.save(lob).getLob(), LobModel.class);
        } catch (DataIntegrityViolationException e) {
            throw new BadRequestException("LOB with code already exists: ");
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    @Transactional
    @Override
    public boolean softDeleteById(Long tenantId, Long id) {
        authService.check(getCurrentUser(), AuthZ.ResourceType.LOB, String.valueOf(id), tenantId, AuthZ.Action.MANAGE);

        LobEntity lob = lobRepository.findById(tenantId, id).orElseThrow(() -> new NotFoundException("Lob not found"));
        lob.setRecordStatus(RecordStatus.SUSPENDED.name());
        lobRepository.save(lob);
        return true;
    }

    // create method update by id. get lob from repository by id. if lob is not found, throw not found exception.
    // check that code is not changed. if changed, throw bad request exception.
    // update lob with payload. return updated lob.
    @Transactional
    @Override
    public LobModel update(Long tenantId, LobModel lobModel) {
        authService.check(getCurrentUser(), AuthZ.ResourceType.LOB, lobModel.getMpCode(), tenantId, AuthZ.Action.MANAGE);

        LobEntity lob = lobRepository.findByCode(tenantId, lobModel.getMpCode()).orElseThrow(() -> new NotFoundException("Lob not found"));

        //lobModel = syncCoversVars(lobModel);

        String payloadJson;
        try {
            payloadJson = objectMapper.writeValueAsString(lobModel);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

        lob.setLob(payloadJson);
        lob.setName(lobModel.getMpName());
        try {
            return objectMapper.readValue(lobRepository.save(lob).getLob(), LobModel.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    
    private LobModel syncCoversVars(LobModel lobModel) {
        if (lobModel == null) {
            return null;
        }

        List<LobVar> existingVars = lobModel.getMpVars();
        List<LobVar> vars;

        if (existingVars == null) {
            vars = new ArrayList<>();
        } else {
            // Create a new list to avoid potential issues with unmodifiable lists
            vars = new ArrayList<>(existingVars);
        }

        // get id of covers var by code. if not found or found more than 1 time that raise exception - unprocessable entity exception
        List<LobVar> coversNodes = vars.stream()
                .filter(v -> v != null && "covers".equals(v.getVarCode()))
                .toList();
        if (coversNodes.isEmpty()) {
            throw new UnprocessableEntityException("LOB mpVars: no variable with varCode 'covers'");
        }
        if (coversNodes.size() > 1) {
            throw new UnprocessableEntityException("LOB mpVars: multiple variables with varCode 'covers'");
        }
        LobVar coversVar = coversNodes.get(0);
        Long coversId = coversVar.getId();
        if (coversId == null) {
            throw new UnprocessableEntityException("LOB mpVars: covers variable has no id");
        }

        // Remove existing cover-related vars recursively by tree structure
        Set<Long> subtreeIds = coversSubtreeIds(vars, coversVar.getId());
        removeVarsInCoversSubtree(vars, subtreeIds);

        List<LobCover> mpCovers = lobModel.getMpCovers();

        if (mpCovers != null) {
            for (LobCover cover : mpCovers) {
                if (cover == null || cover.getCoverCode() == null || cover.getCoverCode().isBlank()) {
                    continue;
                }
                String code = cover.getCoverCode().trim();
                LobVar coverVar = coverVar(code);
                coverVar.setParent_id(coversId);
                coverVar.setId(schemaService.nextId());
                coverVar.setIsSystem(true);
                vars.add(coverVar);

                addPvVarAsChild(vars, PvVar.varSumInsured(code), coverVar.getId());
                addPvVarAsChild(vars, PvVar.varPremium(code), coverVar.getId());
                addPvVarAsChild(vars, PvVar.varDeductibleNr(code), coverVar.getId());
                //addPvVarAsChild(vars, PvVar.varLimitMin(code), coverVar.getId());
                //addPvVarAsChild(vars, PvVar.varLimitMax(code), coverVar.getId());
            }
        }

        lobModel.setMpVars(vars);
        return lobModel;
    }

    /**
     * All {@code id} values in the subtree rooted at {@code rootId} ({@code parent_id} links), including {@code rootId}.
     */
    private static Set<Long> coversSubtreeIds(List<LobVar> vars, Long rootId) {
        Set<Long> ids = new HashSet<>();
        ids.add(rootId);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (LobVar v : vars) {
                if (v == null || v.getId() == null) {
                    continue;
                }
                if (v.getParent_id() != null && ids.contains(v.getParent_id()) && ids.add(v.getId())) {
                    changed = true;
                }
            }
        }
        ids.remove(rootId);
        return ids;
    }

    private static void removeVarsInCoversSubtree(List<LobVar> vars, Set<Long> subtreeIds) {
        vars.removeIf(v -> {
            if (v == null) {
                return false;
            }
            if (v.getId() != null && subtreeIds.contains(v.getId())) {
                return true;
            }
            return v.getParent_id() != null && subtreeIds.contains(v.getParent_id());
        });
    }

    private void addPvVarAsChild(List<LobVar> vars, PvVar p, Long parentId) {
        LobVar l = lobVarFromPvVar(p);
        l.setParent_id(parentId);
        l.setId(schemaService.nextId());
        l.setIsSystem(true);
        vars.add(l);
    }

    private static LobVar lobVarFromPvVar(PvVar p) {
        LobVar l = new LobVar();
        l.setVarCode(p.getVarCode());
        l.setVarName(p.getVarName());
        l.setVarPath(p.getVarPath());
        l.setVarType(p.getVarType());
        l.setVarValue(p.getVarValue() != null ? p.getVarValue() : "");
        l.setVarDataType(p.getVarDataType());
        l.setVarNr(p.getVarNr());
        l.setVarList(p.getVarList());
        l.setIsSystem(p.getIsSystem());
        l.setIsDeleted(p.getIsDeleted());
        l.setName(p.getName());
        return l;
    }

    private static LobVar coverVar(String code) {
        LobVar l = new LobVar();
        l.setVarCode("co_" + code);
        l.setVarName("Покрытие " + code);
        l.setVarPath("insuredObjects[0].coverages[?(@.coverageCode == \"" + code + "\")]");
        l.setVarType("OBJECT");
        l.setVarDataType(VarDataType.OBJECT);
        l.setVarValue("");
        return l;
    }

    @Override
    @Transactional
    public void appendSchemaAttributeAsDeleted(Long tenantId, LobVar schemaVar) {
        if (schemaVar == null || schemaVar.getVarCode() == null || schemaVar.getVarCode().isBlank()) {
            return;
        }
        String code = schemaVar.getVarCode().trim();

        for (LobEntity entity : lobRepository.findActiveByTid(tenantId)) {
            LobModel model;
            try {
                model = objectMapper.readValue(entity.getLob(), LobModel.class);
            } catch (JsonProcessingException ex) {
                throw new RuntimeException("Failed to parse LOB JSON for code=" + entity.getCode(), ex);
            }

            List<LobVar> vars = model.getMpVars();
            if (vars == null) {
                vars = new ArrayList<>();
            } else {
                vars = new ArrayList<>(vars);
            }
            boolean exists = vars.stream()
                    .anyMatch(v -> v != null && code.equals(v.getVarCode()));
            if (!exists) {
                vars.add(copyAsDeletedLobVar(schemaVar));
                model.setMpVars(vars);
                try {
                    entity.setLob(objectMapper.writeValueAsString(model));
                } catch (JsonProcessingException ex) {
                    throw new RuntimeException("Failed to write LOB JSON for code=" + entity.getCode(), ex);
                }
                lobRepository.save(entity);
            }

            appendAttributeToDevProductsOfLob(tenantId, entity.getCode(), schemaVar, code);
        }
    }

    /**
     * DEV-версии продуктов LOB через {@link ProductService#addVar}
     * ({@code pt_products} ACTIVE с {@code lob} и {@code dev_version_no}).
     */
    private void appendAttributeToDevProductsOfLob(
            Long tenantId, String lobCode, LobVar schemaVar, String varCode) {
        if (lobCode == null || lobCode.isBlank()) {
            return;
        }
        ProductService productsApi = productService.getObject();
        List<ProductEntity> products =
                productRepository.findActiveByTidAndLobWithDevVersion(tenantId, lobCode);
        for (ProductEntity product : products) {
            Long versionNo = product.getDevVersionNo();
            if (versionNo == null) {
                continue;
            }
            try {
                // addVar runs in REQUIRES_NEW — failures must not mark schema TX rollback-only
                productsApi.addVar(
                        tenantId, product.getId(), versionNo, copyAsDeletedPvVar(schemaVar));
            } catch (BadRequestException ex) {
                // varCode уже есть в продукте
                log.debug(
                        "Skip addVar (already exists): productId={}, versionNo={}, varCode={}",
                        product.getId(),
                        versionNo,
                        varCode);
            } catch (UnprocessableEntityException | NotFoundException | ForbiddenException ex) {
                log.warn(
                        "Skip addVar for productId={}, versionNo={}, lob={}: {}",
                        product.getId(),
                        versionNo,
                        lobCode,
                        ex.getMessage());
            } catch (RuntimeException ex) {
                log.warn(
                        "Skip addVar for productId={}, versionNo={}, lob={}, varCode={}: {}",
                        product.getId(),
                        versionNo,
                        lobCode,
                        varCode,
                        ex.getMessage());
            }
        }
    }

    private static LobVar copyAsDeletedLobVar(LobVar src) {
        return LobVar.builder()
                .id(src.getId())
                .parent_id(src.getParent_id())
                .varCode(src.getVarCode())
                .varName(src.getVarName())
                .varPath(src.getVarPath())
                .varType(src.getVarType())
                .varDataType(src.getVarDataType())
                .varValue(src.getVarValue() != null ? src.getVarValue() : "")
                .varNr(src.getVarNr())
                .varList(src.getVarList())
                .isSystem(src.getIsSystem())
                .isDeleted(true)
                .build();
    }

    private static PvVar copyAsDeletedPvVar(LobVar src) {
        PvVar v = new PvVar(src);
        v.setIsDeleted(true);
        v.setIsSystem(src.getIsSystem());
        v.setIsOptional(true);
        v.setIsTarifFactor(false);
        return v;
    }

    @Override
    @Transactional
    public void syncSchemaAttributeUpdate(Long tenantId, LobVar schemaVar) {
        if (schemaVar == null) {
            return;
        }
        syncSchemaAttributeUpdate(tenantId, schemaVar, schemaVar.getVarCode());
    }

    @Override
    @Transactional
    public void syncSchemaAttributeUpdate(Long tenantId, LobVar schemaVar, String previousVarCode) {
        if (schemaVar == null || schemaVar.getVarCode() == null || schemaVar.getVarCode().isBlank()) {
            return;
        }
        String newCode = schemaVar.getVarCode().trim();
        String oldCode = previousVarCode != null && !previousVarCode.isBlank()
                ? previousVarCode.trim()
                : newCode;
        boolean renamed = !oldCode.equals(newCode);
        ProductService productsApi = productService.getObject();

        for (LobEntity entity : lobRepository.findActiveByTid(tenantId)) {
            LobModel model;
            try {
                model = objectMapper.readValue(entity.getLob(), LobModel.class);
            } catch (JsonProcessingException ex) {
                throw new RuntimeException("Failed to parse LOB JSON for code=" + entity.getCode(), ex);
            }
            List<LobVar> vars = model.getMpVars();
            if (vars == null || vars.isEmpty()) {
                continue;
            }
            boolean changed = false;
            for (LobVar v : vars) {
                if (v == null) {
                    continue;
                }
                boolean match = (schemaVar.getId() != null && schemaVar.getId().equals(v.getId()))
                        || oldCode.equals(v.getVarCode())
                        || newCode.equals(v.getVarCode());
                if (!match) {
                    continue;
                }
                v.setId(schemaVar.getId());
                v.setParent_id(schemaVar.getParent_id());
                v.setVarCode(newCode);
                v.setVarName(schemaVar.getVarName());
                v.setVarPath(schemaVar.getVarPath());
                v.setVarType(schemaVar.getVarType());
                v.setVarDataType(schemaVar.getVarDataType());
                v.setVarValue(schemaVar.getVarValue() != null ? schemaVar.getVarValue() : "");
                v.setVarNr(schemaVar.getVarNr());
                v.setVarList(schemaVar.getVarList());
                v.setIsSystem(schemaVar.getIsSystem());
                changed = true;
            }
            if (changed) {
                try {
                    entity.setLob(objectMapper.writeValueAsString(model));
                } catch (JsonProcessingException ex) {
                    throw new RuntimeException("Failed to write LOB JSON for code=" + entity.getCode(), ex);
                }
                lobRepository.save(entity);
            }

            if (entity.getCode() == null || entity.getCode().isBlank()) {
                continue;
            }
            for (ProductEntity product :
                    productRepository.findActiveByTidAndLobWithDevVersion(tenantId, entity.getCode())) {
                Long versionNo = product.getDevVersionNo();
                if (versionNo == null) {
                    continue;
                }
                try {
                    if (renamed) {
                        productsApi.deleteVar(tenantId, product.getId(), versionNo, oldCode);
                        productsApi.addVar(
                                tenantId, product.getId(), versionNo, copyAsDeletedPvVar(schemaVar));
                    } else {
                        PvVar pv = new PvVar(schemaVar);
                        productsApi.updateVar(tenantId, product.getId(), versionNo, pv);
                    }
                } catch (RuntimeException ex) {
                    log.warn(
                            "Skip product sync productId={}, versionNo={}, varCode={}: {}",
                            product.getId(),
                            versionNo,
                            newCode,
                            ex.getMessage());
                }
            }
        }
    }

    @Override
    @Transactional
    public void syncSchemaAttributeDelete(Long tenantId, String varCode) {
        if (varCode == null || varCode.isBlank()) {
            return;
        }
        String code = varCode.trim();
        ProductService productsApi = productService.getObject();

        for (LobEntity entity : lobRepository.findActiveByTid(tenantId)) {
            LobModel model;
            try {
                model = objectMapper.readValue(entity.getLob(), LobModel.class);
            } catch (JsonProcessingException ex) {
                throw new RuntimeException("Failed to parse LOB JSON for code=" + entity.getCode(), ex);
            }
            List<LobVar> vars = model.getMpVars();
            if (vars == null || vars.isEmpty()) {
                continue;
            }
            boolean changed = false;
            for (LobVar v : vars) {
                if (v != null && code.equals(v.getVarCode()) && !v.getIsDeleted()) {
                    v.setIsDeleted(true);
                    changed = true;
                }
            }
            if (changed) {
                try {
                    entity.setLob(objectMapper.writeValueAsString(model));
                } catch (JsonProcessingException ex) {
                    throw new RuntimeException("Failed to write LOB JSON for code=" + entity.getCode(), ex);
                }
                lobRepository.save(entity);
            }

            if (entity.getCode() == null || entity.getCode().isBlank()) {
                continue;
            }
            for (ProductEntity product :
                    productRepository.findActiveByTidAndLobWithDevVersion(tenantId, entity.getCode())) {
                Long versionNo = product.getDevVersionNo();
                if (versionNo == null) {
                    continue;
                }
                try {
                    productsApi.deleteVar(tenantId, product.getId(), versionNo, code);
                } catch (RuntimeException ex) {
                    log.warn(
                            "Skip deleteVar productId={}, versionNo={}, varCode={}: {}",
                            product.getId(),
                            versionNo,
                            code,
                            ex.getMessage());
                }
            }
        }
    }

    private static final String EXT_PARENT_POLICY = "POLICY";
    private static final String EXT_PARENT_INSOBJECT = "INSOBJECT";
    private static final String EXT_CONTAINER_POLICY = "pl_attr";
    private static final String EXT_CONTAINER_INSOBJECT = "io_attr";
    private static final String EXT_PREFIX_POLICY = "pl_attr_";
    private static final String EXT_PREFIX_INSOBJECT = "io_attr_";
    /** camelCase: первый символ a-z, далее латиница и цифры. */
    private static final String EXT_CODE_PATTERN = "^[a-z][a-zA-Z0-9]*$";

    @Override
    @Transactional
    public LobModel reloadSchema(Long tenantId, Long lobId) {
        LobEntity entity = requireLobEntity(tenantId, lobId, AuthZ.Action.MANAGE);
        LobModel lob = readLobModel(entity);
        List<LobVar> lobVars = lob.getMpVars() != null ? new ArrayList<>(lob.getMpVars()) : List.of();

        List<LobVar> schemaVars = schemaService.getAttributes(tenantId, SchemaService.INSURANCE_CONTRACT);
        if (schemaVars == null) {
            schemaVars = List.of();
        }
        // LinkedHashMap — стабильный порядок: сначала схема, потом добавленные из LOB
        Map<String, LobVar> byCode = new HashMap<>();
        Map<Long, Long> lobIdToSchemaId = new HashMap<>();
        List<LobVar> result = new ArrayList<>();

        for (LobVar sv : schemaVars) {
            if (sv == null || sv.getVarCode() == null || sv.getVarCode().isBlank()) {
                continue;
            }
            LobVar copy = copyLobVar(sv);
            copy.setIsDeleted(true);
            byCode.put(copy.getVarCode(), copy);
            result.add(copy);
            if (sv.getId() != null) {
                lobIdToSchemaId.put(sv.getId(), sv.getId());
            }
        }

        Map<Long, LobVar> lobById = new HashMap<>();
        for (LobVar lv : lobVars) {
            if (lv != null && lv.getId() != null) {
                lobById.put(lv.getId(), lv);
            }
        }

        Set<Long> transferIds = new HashSet<>();
        collectSubtreeIds(lobById, findLobVarIdByCode(lobVars, EXT_CONTAINER_POLICY), transferIds);
        collectSubtreeIds(lobById, findLobVarIdByCode(lobVars, EXT_CONTAINER_INSOBJECT), transferIds);
        for (LobVar lv : lobVars) {
            if (lv != null && "TEXT".equals(lv.getVarType()) && lv.getId() != null) {
                transferIds.add(lv.getId());
            }
        }

        // родители раньше детей
        List<LobVar> toTransfer = new ArrayList<>();
        for (LobVar lv : lobVars) {
            if (lv != null && lv.getId() != null && transferIds.contains(lv.getId())) {
                toTransfer.add(lv);
            }
        }
        toTransfer.sort(Comparator
                .comparing((LobVar v) -> v.getParent_id() != null)
                .thenComparing(v -> v.getParent_id() == null ? 0L : v.getParent_id())
                .thenComparing(v -> v.getId() == null ? 0L : v.getId()));

        for (LobVar lv : toTransfer) {
            String code = lv.getVarCode();
            if (code == null || code.isBlank()) {
                continue;
            }
            LobVar existing = byCode.get(code);
            if (existing != null) {
                if (lv.getId() != null && existing.getId() != null) {
                    lobIdToSchemaId.put(lv.getId(), existing.getId());
                }
                continue;
            }
            LobVar copy = copyLobVar(lv);
            Long parentLobId = lv.getParent_id();
            if (parentLobId != null) {
                Long remapped = lobIdToSchemaId.get(parentLobId);
                if (remapped != null) {
                    copy.setParent_id(remapped);
                } else {
                    LobVar lobParent = lobById.get(parentLobId);
                    if (lobParent != null && lobParent.getVarCode() != null) {
                        LobVar schemaParent = byCode.get(lobParent.getVarCode());
                        if (schemaParent != null) {
                            copy.setParent_id(schemaParent.getId());
                        }
                    }
                }
            }
            byCode.put(code, copy);
            result.add(copy);
            if (lv.getId() != null && copy.getId() != null) {
                lobIdToSchemaId.put(lv.getId(), copy.getId());
            }
        }

        for (LobVar lv : lobVars) {
            if (lv == null || lv.getVarCode() == null || lv.getVarCode().isBlank()) {
                continue;
            }
            LobVar target = byCode.get(lv.getVarCode());
            if (target == null) {
                continue;
            }
            target.setVarList(lv.getVarList());
            target.setVarValue(lv.getVarValue() != null ? lv.getVarValue() : "");
            target.setIsDeleted(lv.getIsDeleted());
        }

        // Живые дети → родитель-OBJECT тоже живой (подъём по дереву до корня)
        undeleteObjectsWithLiveChildren(result);

        lob.setMpVars(result);
        persistLobModel(entity, lob);
        return lob;
    }

    /**
     * Нельзя: OBJECT {@code isDeleted=true}, а у него есть дети с {@code isDeleted=false}.
     * Обход сверху вниз по уровням; при наличии живого ребёнка родитель становится неудалённым.
     * Несколько проходов — чтобы «оживить» цепочку предков.
     */
    private static void undeleteObjectsWithLiveChildren(List<LobVar> vars) {
        if (vars == null || vars.isEmpty()) {
            return;
        }
        Map<Long, LobVar> byId = new HashMap<>();
        Map<Long, List<LobVar>> childrenByParent = new HashMap<>();
        for (LobVar v : vars) {
            if (v == null) {
                continue;
            }
            if (v.getId() != null) {
                byId.put(v.getId(), v);
            }
            if (v.getParent_id() != null) {
                childrenByParent.computeIfAbsent(v.getParent_id(), k -> new ArrayList<>()).add(v);
            }
        }

        // уровни сверху вниз: корни (parent_id == null), затем их дети, …
        List<LobVar> topDown = orderTopDown(vars, byId);

        boolean changed;
        do {
            changed = false;
            for (LobVar v : topDown) {
                if (v == null || v.getId() == null) {
                    continue;
                }
                if (!"OBJECT".equals(v.getVarType())) {
                    continue;
                }
                if (!v.getIsDeleted()) {
                    continue;
                }
                List<LobVar> children = childrenByParent.getOrDefault(v.getId(), List.of());
                boolean hasLiveChild = false;
                for (LobVar c : children) {
                    if (c != null && !c.getIsDeleted()) {
                        hasLiveChild = true;
                        break;
                    }
                }
                if (hasLiveChild) {
                    v.setIsDeleted(false);
                    changed = true;
                }
            }
        } while (changed);
    }

    /** BFS от корней ({@code parent_id == null}) вниз по {@code parent_id}. */
    private static List<LobVar> orderTopDown(List<LobVar> vars, Map<Long, LobVar> byId) {
        Map<Long, List<LobVar>> childrenByParent = new HashMap<>();
        List<LobVar> roots = new ArrayList<>();
        for (LobVar v : vars) {
            if (v == null) {
                continue;
            }
            Long p = v.getParent_id();
            if (p == null || !byId.containsKey(p)) {
                roots.add(v);
            } else {
                childrenByParent.computeIfAbsent(p, k -> new ArrayList<>()).add(v);
            }
        }
        List<LobVar> ordered = new ArrayList<>();
        ArrayDeque<LobVar> q = new ArrayDeque<>(roots);
        Set<Long> seen = new HashSet<>();
        while (!q.isEmpty()) {
            LobVar v = q.removeFirst();
            if (v.getId() != null && !seen.add(v.getId())) {
                continue;
            }
            ordered.add(v);
            if (v.getId() == null) {
                continue;
            }
            for (LobVar c : childrenByParent.getOrDefault(v.getId(), List.of())) {
                q.addLast(c);
            }
        }
        // на случай обрывов parent_id — докинуть оставшиеся
        for (LobVar v : vars) {
            if (v != null && (v.getId() == null || !seen.contains(v.getId()))) {
                ordered.add(v);
            }
        }
        return ordered;
    }

    private static Long findLobVarIdByCode(List<LobVar> vars, String varCode) {
        if (vars == null || varCode == null) {
            return null;
        }
        for (LobVar v : vars) {
            if (v != null && varCode.equals(v.getVarCode()) && v.getId() != null) {
                return v.getId();
            }
        }
        return null;
    }

    private static void collectSubtreeIds(Map<Long, LobVar> byId, Long rootId, Set<Long> out) {
        if (rootId == null || byId == null || !byId.containsKey(rootId)) {
            return;
        }
        ArrayDeque<Long> q = new ArrayDeque<>();
        q.add(rootId);
        while (!q.isEmpty()) {
            Long id = q.removeFirst();
            if (!out.add(id)) {
                continue;
            }
            for (LobVar v : byId.values()) {
                if (v != null && id.equals(v.getParent_id()) && v.getId() != null) {
                    q.add(v.getId());
                }
            }
        }
    }

    private static LobVar copyLobVar(LobVar src) {
        return LobVar.builder()
                .id(src.getId())
                .parent_id(src.getParent_id())
                .varCode(src.getVarCode())
                .varName(src.getVarName())
                .varPath(src.getVarPath())
                .varType(src.getVarType())
                .varDataType(src.getVarDataType())
                .varValue(src.getVarValue() != null ? src.getVarValue() : "")
                .varNr(src.getVarNr())
                .varList(src.getVarList())
                .isSystem(src.getIsSystem())
                .isDeleted(src.getIsDeleted())
                .defaultState(src.getDefaultState())
                .masterDocumentId(src.getMasterDocumentId())
                .build();
    }

    @Override
    public List<LobVar> listExtensionAttributes(Long tenantId, Long lobId) {
        LobModel lob = requireLobModel(tenantId, lobId, AuthZ.Action.VIEW);
        return extensionAttrsOf(lob);
    }

    @Override
    @Transactional
    public LobVar createExtensionAttribute(Long tenantId, Long lobId, LobExtensionAttributeRequest request) {
        LobEntity entity = requireLobEntity(tenantId, lobId, AuthZ.Action.MANAGE);
        LobModel lob = readLobModel(entity);

        ExtensionParent parent = resolveExtensionParent(request != null ? request.getParent() : null);
        String code = validateExtensionCode(request != null ? request.getCode() : null);
        VarDataType dataType = requireScalarDataType(request != null ? request.getVarDataType() : null);
        String varName = requireNonBlank(request != null ? request.getVarName() : null, "varName");

        List<LobVar> vars = ensureMpVarsList(lob);
        LobVar container = ensureContainerInLob(tenantId, vars, parent.containerVarCode);
        String varCode = parent.varCodePrefix + code;
        if (vars.stream().anyMatch(v -> v != null && varCode.equals(v.getVarCode()))) {
            throw new BadRequestException("Attribute varCode already exists in LOB: " + varCode);
        }

        LobVar lobVar = new LobVar();
        lobVar.setId(schemaService.nextId());
        lobVar.setParent_id(container.getId());
        lobVar.setVarCode(varCode);
        lobVar.setVarName(varName.trim());
        lobVar.setVarPath(parent.pathPrefix + code);
        lobVar.setVarType("IN");
        lobVar.setVarDataType(dataType);
        lobVar.setVarValue("");
        lobVar.setVarNr("0");
        lobVar.setVarList(blankToNull(request.getVarList()));
        lobVar.setIsSystem(false);
        lobVar.setIsDeleted(false);
        lobVar.setDefaultState("ENABLED");

        vars.add(lobVar);
        lob.setMpVars(vars);
        persistLobModel(entity, lob);
        return lobVar;
    }

    @Override
    @Transactional
    public LobVar updateExtensionAttribute(
            Long tenantId, Long lobId, Long attrId, LobExtensionAttributeRequest request) {
        LobEntity entity = requireLobEntity(tenantId, lobId, AuthZ.Action.MANAGE);
        LobModel lob = readLobModel(entity);
        if (attrId == null) {
            throw new BadRequestException("attrId is required");
        }
        LobVar existing = findExtensionAttrInLob(lob, attrId);
        VarDataType dataType = requireScalarDataType(
                request != null && request.getVarDataType() != null
                        ? request.getVarDataType()
                        : existing.getVarDataType());
        String varName = request != null && request.getVarName() != null && !request.getVarName().isBlank()
                ? request.getVarName().trim()
                : existing.getVarName();
        if (varName == null || varName.isBlank()) {
            throw new BadRequestException("varName cannot be empty");
        }

        existing.setVarName(varName);
        existing.setVarDataType(dataType);
        if (request != null && request.getVarList() != null) {
            existing.setVarList(blankToNull(request.getVarList()));
        }
        persistLobModel(entity, lob);
        return existing;
    }

    @Override
    @Transactional
    public void deleteExtensionAttribute(Long tenantId, Long lobId, Long attrId) {
        LobEntity entity = requireLobEntity(tenantId, lobId, AuthZ.Action.MANAGE);
        LobModel lob = readLobModel(entity);
        if (attrId == null) {
            throw new BadRequestException("attrId is required");
        }
        findExtensionAttrInLob(lob, attrId);
        List<LobVar> vars = ensureMpVarsList(lob);
        vars.removeIf(v -> v != null && attrId.equals(v.getId()));
        lob.setMpVars(vars);
        persistLobModel(entity, lob);
    }

    private LobModel requireLobModel(Long tenantId, Long lobId, AuthZ.Action action) {
        LobEntity entity = requireLobEntity(tenantId, lobId, action);
        return readLobModel(entity);
    }

    private LobEntity requireLobEntity(Long tenantId, Long lobId, AuthZ.Action action) {
        if (lobId == null) {
            throw new BadRequestException("lobId is required");
        }
        LobEntity entity = lobRepository.findById(tenantId, lobId)
                .orElseThrow(() -> new NotFoundException("Lob not found: " + lobId));
        authService.check(
                getCurrentUser(),
                AuthZ.ResourceType.LOB,
                entity.getCode(),
                tenantId,
                action);
        return entity;
    }

    private LobModel readLobModel(LobEntity entity) {
        try {
            return objectMapper.readValue(entity.getLob(), LobModel.class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to parse LOB JSON for id=" + entity.getId(), e);
        }
    }

    private void persistLobModel(LobEntity entity, LobModel lob) {
        try {
            entity.setLob(objectMapper.writeValueAsString(lob));
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to write LOB JSON for id=" + entity.getId(), e);
        }
        lobRepository.save(entity);
    }

    private static List<LobVar> ensureMpVarsList(LobModel lob) {
        List<LobVar> vars = lob.getMpVars();
        if (vars == null) {
            vars = new ArrayList<>();
            lob.setMpVars(vars);
        } else {
            vars = new ArrayList<>(vars);
            lob.setMpVars(vars);
        }
        return vars;
    }

    private static List<LobVar> extensionAttrsOf(LobModel lob) {
        List<LobVar> vars = lob.getMpVars();
        if (vars == null || vars.isEmpty()) {
            return List.of();
        }
        return vars.stream()
                .filter(v -> v != null && v.getVarCode() != null)
                .filter(v -> {
                    String c = v.getVarCode();
                    return c.startsWith(EXT_PREFIX_POLICY) || c.startsWith(EXT_PREFIX_INSOBJECT);
                })
                .collect(Collectors.toList());
    }

    private LobVar findExtensionAttrInLob(LobModel lob, Long attrId) {
        LobVar found = ensureMpVarsList(lob).stream()
                .filter(v -> v != null && attrId.equals(v.getId()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Extension attribute not found: " + attrId));
        String code = found.getVarCode();
        if (code == null
                || !(code.startsWith(EXT_PREFIX_POLICY) || code.startsWith(EXT_PREFIX_INSOBJECT))) {
            throw new BadRequestException("Attribute is not an extension attribute: " + code);
        }
        return found;
    }

    /**
     * Контейнер {@code pl_attr}/{@code io_attr} берётся из mpVars LOB;
     * если нет — копируется из схемы (только в JSON LOB, без записи в таблицу).
     */
    private LobVar ensureContainerInLob(Long tenantId, List<LobVar> vars, String containerVarCode) {
        for (LobVar v : vars) {
            if (v != null && containerVarCode.equals(v.getVarCode())) {
                if (v.getIsDeleted()) {
                    v.setIsDeleted(false);
                }
                return v;
            }
        }
        LobVar fromSchema = schemaService.getAttributes(tenantId, SchemaService.INSURANCE_CONTRACT).stream()
                .filter(v -> v != null && containerVarCode.equals(v.getVarCode()))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(
                        "Schema container not found: " + containerVarCode
                                + " (run migration V20 / ensure pl_attr and io_attr exist)"));
        LobVar copy = new LobVar();
        copy.setId(fromSchema.getId());
        copy.setParent_id(fromSchema.getParent_id());
        copy.setVarCode(fromSchema.getVarCode());
        copy.setVarName(fromSchema.getVarName());
        copy.setVarPath(fromSchema.getVarPath());
        copy.setVarType(fromSchema.getVarType());
        copy.setVarDataType(fromSchema.getVarDataType());
        copy.setVarValue(fromSchema.getVarValue());
        copy.setVarNr(fromSchema.getVarNr());
        copy.setVarList(fromSchema.getVarList());
        copy.setIsSystem(fromSchema.getIsSystem());
        copy.setIsDeleted(false);
        copy.setDefaultState(fromSchema.getDefaultState() != null ? fromSchema.getDefaultState() : "ENABLED");
        vars.add(copy);
        return copy;
    }

    private static ExtensionParent resolveExtensionParent(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new BadRequestException("parent is required (POLICY or INSOBJECT)");
        }
        String n = raw.trim().toUpperCase(Locale.ROOT).replace("-", "").replace("_", "");
        if ("POLICY".equals(n) || "PLATTR".equals(n)) {
            return new ExtensionParent(
                    EXT_PARENT_POLICY, EXT_CONTAINER_POLICY, EXT_PREFIX_POLICY, "attributes.");
        }
        if ("INSOBJECT".equals(n) || "INSUREDOBJECT".equals(n) || "IOATTR".equals(n)) {
            return new ExtensionParent(
                    EXT_PARENT_INSOBJECT,
                    EXT_CONTAINER_INSOBJECT,
                    EXT_PREFIX_INSOBJECT,
                    "insuredObjects[0].attributes.");
        }
        throw new BadRequestException("parent must be POLICY or INSOBJECT");
    }

    private static String validateExtensionCode(String code) {
        if (code == null || code.isBlank()) {
            throw new BadRequestException("code cannot be empty");
        }
        String trimmed = code.trim();
        if (!trimmed.matches(EXT_CODE_PATTERN)) {
            throw new BadRequestException(
                    "code: camelCase — first char lowercase latin, then latin letters and digits only");
        }
        if (EXT_PREFIX_POLICY.length() + trimmed.length() > 50) {
            throw new BadRequestException("code is too long");
        }
        return trimmed;
    }

    private static VarDataType requireScalarDataType(VarDataType dataType) {
        if (dataType == null) {
            throw new BadRequestException("varDataType is required (STRING or NUMBER)");
        }
        if (dataType != VarDataType.STRING && dataType != VarDataType.NUMBER) {
            throw new BadRequestException("varDataType must be STRING or NUMBER");
        }
        return dataType;
    }

    private static String requireNonBlank(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new BadRequestException(field + " cannot be empty");
        }
        return value;
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private record ExtensionParent(
            String parentKey, String containerVarCode, String varCodePrefix, String pathPrefix) {}
}