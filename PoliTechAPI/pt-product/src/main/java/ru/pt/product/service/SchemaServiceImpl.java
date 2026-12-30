package ru.pt.product.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.ForbiddenException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.product.ContractModelDto;
import ru.pt.api.dto.product.LobModel;
import ru.pt.api.dto.product.LobVar;
import ru.pt.api.dto.product.VarDataType;
import ru.pt.api.dto.schema.AttributeDefaultState;
import ru.pt.api.dto.schema.ContractSchemaExportDto;
import ru.pt.api.dto.schema.ContractSchemaNodeDto;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.auth.AuthZ;
import ru.pt.api.service.auth.AuthorizationService;
import ru.pt.api.service.product.LobService;
import ru.pt.api.service.schema.SchemaService;
import ru.pt.auth.security.SecurityContextHelper;
import ru.pt.product.entity.AttributeDefEntity;
import ru.pt.product.entity.ContractModelEntity;
import ru.pt.product.repository.AttributeDefRepository;
import ru.pt.product.repository.ContractModelRepository;

import java.math.BigDecimal;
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

@Service
@RequiredArgsConstructor
public class SchemaServiceImpl implements SchemaService {

    
    /**
     * Как в SQL: {@code ORDER BY parent_id NULLS FIRST, var_ord NULLS LAST, id}.
     */
    private static final Comparator<AttributeDefEntity> SCHEMA_TREE_ORDER = Comparator
            .comparing((AttributeDefEntity e) -> e.getParentId() != null)
            .thenComparing(AttributeDefEntity::getParentId, Comparator.nullsFirst(Long::compareTo))
            .thenComparing(e -> e.getVarOrd() != null ? e.getVarOrd() : Long.MAX_VALUE)
            .thenComparing(AttributeDefEntity::getId);

    private final ContractModelRepository contractModelRepository;
    private final AttributeDefRepository attributeDefRepository;
    /** {@link ObjectProvider} — без цикла конструктора с {@link LobServiceImpl} (он зависит от SchemaService). */
    private final ObjectProvider<LobService> lobService;
    private final AuthorizationService authorizationService;
    private final SecurityContextHelper securityContextHelper;
   
    private final ObjectMapper objectMapper;

    @PersistenceContext
    private EntityManager entityManager;

    private AuthenticatedUser getCurrentUser() {
        return securityContextHelper.getCurrentUser()
                .orElseThrow(() -> new ForbiddenException("User not authenticated"));
    }

//    private Long tenantIdFromCode(String tenantCode) {
//        return tenantService.getTenant(tenantCode).id();
//    }

    private void assertNodeInSchema(Long nodeId, Long tid, String documentId) {
        if (!attributeDefRepository.existsByIdAndTenantIdAndDocumentId(nodeId, tid, documentId)) {
            throw new NotFoundException("Schema node not found: " + nodeId);
        }
    }

    private static long parseVarOrd(String varNr) {
        if (varNr == null || varNr.isBlank()) {
            return 0L;
        }
        try {
            return Long.parseLong(varNr.trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String varDataTypeToDb(VarDataType t) {
        return t == null ? VarDataType.STRING.name() : t.name();
    }

    /**
     * Metadata JSON собирается по {@code var_path} (JsonPath), не по {@code var_code} и не по дереву
     * {@code parent_id}. Фильтры {@code [?()]} / {@code [*]} / {@code []} для записи скелета
     * сводятся к {@code [0]}.
     */
    private static String normalizePathForSkeleton(String varPath) {
        if (varPath == null) {
            return "";
        }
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

    private record PathSeg(String name, int index, boolean arrayIndex) {
        static PathSeg prop(String name) {
            return new PathSeg(name, -1, false);
        }

        static PathSeg index(int index) {
            return new PathSeg(null, index, true);
        }
    }

    private static List<PathSeg> parseNormalizedPath(String path) {
        List<PathSeg> segs = new ArrayList<>();
        int i = 0;
        while (i < path.length()) {
            char ch = path.charAt(i);
            if (ch == '.') {
                i++;
                continue;
            }
            if (ch == '[') {
                int end = path.indexOf(']', i);
                if (end < 0) {
                    break;
                }
                String inside = path.substring(i + 1, end).trim();
                try {
                    segs.add(PathSeg.index(Integer.parseInt(inside)));
                } catch (NumberFormatException ignored) {
                    return List.of();
                }
                i = end + 1;
                continue;
            }
            int start = i;
            while (i < path.length()) {
                char c = path.charAt(i);
                if (c == '.' || c == '[') {
                    break;
                }
                i++;
            }
            String name = path.substring(start, i).trim();
            if (!name.isEmpty()) {
                segs.add(PathSeg.prop(name));
            }
        }
        return segs;
    }

    /** Запись значения по нормализованному пути; создаёт промежуточные object/array. */
    private void putAtPath(ObjectNode root, String normalizedPath, JsonNode value) {
        List<PathSeg> segs = parseNormalizedPath(normalizedPath);
        if (segs.isEmpty()) {
            return;
        }
        JsonNode cursor = root;
        for (int i = 0; i < segs.size() - 1; i++) {
            PathSeg seg = segs.get(i);
            PathSeg next = segs.get(i + 1);
            if (seg.arrayIndex()) {
                if (!(cursor instanceof ArrayNode arr)) {
                    return;
                }
                while (arr.size() <= seg.index()) {
                    arr.addNull();
                }
                JsonNode el = arr.get(seg.index());
                if (next.arrayIndex()) {
                    if (!(el instanceof ArrayNode)) {
                        el = objectMapper.createArrayNode();
                        arr.set(seg.index(), el);
                    }
                } else if (!(el instanceof ObjectNode)) {
                    el = objectMapper.createObjectNode();
                    arr.set(seg.index(), el);
                }
                cursor = el;
            } else {
                if (!(cursor instanceof ObjectNode obj)) {
                    return;
                }
                JsonNode child = obj.get(seg.name());
                if (next.arrayIndex()) {
                    if (!(child instanceof ArrayNode)) {
                        child = objectMapper.createArrayNode();
                        obj.set(seg.name(), child);
                    }
                } else if (!(child instanceof ObjectNode)) {
                    child = objectMapper.createObjectNode();
                    obj.set(seg.name(), child);
                }
                cursor = child;
            }
        }
        PathSeg last = segs.get(segs.size() - 1);
        if (last.arrayIndex()) {
            if (!(cursor instanceof ArrayNode arr)) {
                return;
            }
            while (arr.size() <= last.index()) {
                arr.addNull();
            }
            arr.set(last.index(), value);
        } else if (cursor instanceof ObjectNode obj) {
            obj.set(last.name(), value);
        }
    }

    /** Заглушка для листа метаданных. */
    private JsonNode leafTemplateNode(AttributeDefEntity e) {
        JsonNodeFactory f = objectMapper.getNodeFactory();
        if (e.getVarValue() != null && !e.getVarValue().isBlank()) {
            return f.textNode(e.getVarValue());
        }
        String dt = e.getVarDataType() != null ? e.getVarDataType().trim().toUpperCase(Locale.ROOT) : "";
        if ("NUMBER".equals(dt)) {
            return f.numberNode(BigDecimal.ZERO);
        }
        if ("BOOLEAN".equals(dt)) {
            return f.booleanNode(false);
        }
        if ("ARRAY_STRING".equals(dt)) {
            return f.arrayNode();
        }
        return f.textNode("");
    }

    /** Карта значений для metadata: ключ = {@code var_path} (сырой или нормализованный), не {@code var_code}. */
    private static String lookupByVarPath(AttributeDefEntity e, Map<String, String> varValues) {
        if (varValues == null || varValues.isEmpty()) {
            return null;
        }
        String raw = e.getVarPath();
        if (raw != null) {
            String trimmed = raw.trim();
            if (!trimmed.isEmpty() && varValues.containsKey(trimmed)) {
                return varValues.get(trimmed);
            }
        }
        String norm = normalizePathForSkeleton(raw);
        if (!norm.isEmpty() && varValues.containsKey(norm)) {
            return varValues.get(norm);
        }
        return null;
    }

    /** При фильтрации оставляем только листья, чей {@code var_path} есть в карте продукта. */
    private static boolean keepByFilter(AttributeDefEntity e, Map<String, String> varValues) {
        return lookupByVarPath(e, varValues) != null;
    }

    private static boolean isSchemaLeaf(
            AttributeDefEntity e, Map<Long, List<AttributeDefEntity>> childrenByParent) {
        return childrenByParent.getOrDefault(e.getId(), List.of()).isEmpty();
    }

    private JsonNode leafValueNode(AttributeDefEntity e, Map<String, String> varValuesOrNull) {
        if (varValuesOrNull == null) {
            return leafTemplateNode(e);
        }
        String fromMap = lookupByVarPath(e, varValuesOrNull);
        if (fromMap != null) {
            return objectMapper.getNodeFactory().textNode(fromMap);
        }
        return objectMapper.getNodeFactory().textNode(e.getVarValue() != null ? e.getVarValue() : "");
    }

    /** Порядок полей в metadata JSON: {@code var_ord}, затем {@code id}. */
    private static final Comparator<AttributeDefEntity> METADATA_VAR_ORD =
            Comparator
                    .comparing((AttributeDefEntity e) -> e.getVarOrd() != null ? e.getVarOrd() : Long.MAX_VALUE)
                    .thenComparing(AttributeDefEntity::getId, Comparator.nullsLast(Long::compareTo));

    /**
     * Скелет / пример JSON: листья {@code IN} кладутся по нормализованному {@code var_path}
     * в порядке {@code var_ord} (порядок ключей в ObjectNode = порядок вставки).
     * {@code varValuesOrNull == null} — полный скелет; иначе только пути из карты
     * (ключи карты — JsonPath / {@code var_path}, не {@code var_code}).
     */
    private ObjectNode buildMetadataDocumentByJsonPath(
            List<AttributeDefEntity> rows, Map<String, String> varValuesOrNull) {
        Map<Long, List<AttributeDefEntity>> childrenByParent = new HashMap<>();
        for (AttributeDefEntity row : rows) {
            Long pid = row.getParentId();
            if (pid != null) {
                childrenByParent.computeIfAbsent(pid, k -> new ArrayList<>()).add(row);
            }
        }

        List<AttributeDefEntity> leaves = new ArrayList<>();
        for (AttributeDefEntity e : rows) {
            String type = e.getVarType() != null ? e.getVarType().trim() : "";
            if (!"IN".equals(type)) {
                continue;
            }
            if (!isSchemaLeaf(e, childrenByParent)) {
                continue;
            }
            if (varValuesOrNull != null && !keepByFilter(e, varValuesOrNull)) {
                continue;
            }
            String path = normalizePathForSkeleton(e.getVarPath());
            if (path.isEmpty()) {
                continue;
            }
            leaves.add(e);
        }
        leaves.sort(METADATA_VAR_ORD);

        ObjectNode document = objectMapper.createObjectNode();
        for (AttributeDefEntity e : leaves) {
            putAtPath(
                    document,
                    normalizePathForSkeleton(e.getVarPath()),
                    leafValueNode(e, varValuesOrNull));
        }
        return document;
    }

    private void validateCode(String code, String fieldName) {
        if (code == null || code.isEmpty()) {
            throw new BadRequestException(fieldName + " code cannot be empty");
        }
        if (!code.matches("^[a-z][a-zA-Z0-9_-]*$")) {
            throw new BadRequestException(fieldName
                    + " code: first char lowercase latin, then latin letters, digits, '_' or '-'");
        }
    }

    private LobVar toLobVar(AttributeDefEntity e) {
        VarDataType vdt = VarDataType.parse(e.getVarDataType());
        String defaultState = AttributeDefaultState.normalize(e.getDefaultState());
        return LobVar.builder()
                .id(e.getId())
                .parent_id(e.getParentId())
                .varNr(e.getVarOrd() != null ? e.getVarOrd().toString() : null)
                .varCode(e.getVarCode())
                .varName(e.getVarName())
                .varType(e.getVarType())
                .varDataType(vdt)
                .varList(e.getVarList())
                .format(e.getVarFormat())
                .example(e.getVarExample())
                .isSystem(e.isSystem())
                .varPath(e.getVarPath())
                .varValue(e.getVarValue() != null ? e.getVarValue() : "")
                .isDeleted(false)
                .defaultState(defaultState)
                .masterDocumentId(blankToNull(e.getMasterDocumentId()))
                .build();
    }

    private List<LobVar> mapTableToLobVars(List<AttributeDefEntity> rows) {
        List<LobVar> result = new ArrayList<>(rows.size());
        for (AttributeDefEntity e : rows) {
            result.add(toLobVar(e));
        }
        return result;
    }

    private static boolean isBlankSchemaJson(String schemaJson) {
        if (schemaJson == null) {
            return true;
        }
        String trimmed = schemaJson.trim();
        return trimmed.isEmpty() || "null".equalsIgnoreCase(trimmed) || "[]".equals(trimmed);
    }

    /**
     * Атрибуты схемы: непустой {@code schema_json} либо запасная сборка из {@code mt_attribute_def}.
     * Числовые {@code id}/{@code parent_id} формируются при загрузке JSON из таблицы.
     */
    private List<LobVar> loadSchemaAttributes(Long tenantId, String contractCode) {
        List<AttributeDefEntity> tableRows =
                attributeDefRepository.findByTenantIdAndDocumentId(tenantId, contractCode);
        tableRows.sort(SCHEMA_TREE_ORDER);

        ContractModelEntity model = contractModelRepository.findByTidAndCode(tenantId, contractCode).orElse(null);
        String schemaJson = model != null ? model.getSchemaJson() : null;
        if (!isBlankSchemaJson(schemaJson)) {
            try {
                List<LobVar> fromJson = objectMapper.readValue(schemaJson, new TypeReference<List<LobVar>>() {});
                if (fromJson != null && !fromJson.isEmpty()) {
                    return enrichSchemaJsonWithTableIds(fromJson, tableRows);
                }
            } catch (JsonProcessingException ignored) {
                // запасная сборка из таблицы
            }
        }
        return mapTableToLobVars(tableRows);
    }

    private static List<LobVar> enrichSchemaJsonWithTableIds(
            List<LobVar> fromJson, List<AttributeDefEntity> tableRows) {
        Map<String, AttributeDefEntity> byCode = new HashMap<>();
        for (AttributeDefEntity row : tableRows) {
            if (row.getVarCode() != null) {
                byCode.put(row.getVarCode(), row);
            }
        }
        List<LobVar> result = new ArrayList<>(fromJson.size());
        for (LobVar src : fromJson) {
            if (src == null) {
                continue;
            }
            LobVar v = src;
            AttributeDefEntity row = v.getVarCode() != null ? byCode.get(v.getVarCode()) : null;
            if (row != null) {
                v.setId(row.getId());
                v.setParent_id(row.getParentId());
            }
            result.add(v);
        }
        return result;
    }

    /** Снимок схемы в {@code schema_json} без числовых id. */
    private void rebuildSchemaJson(Long tenantId, String documentId) {
        if (tenantId == null || documentId == null || documentId.isBlank()) {
            return;
        }
        ContractModelEntity model = contractModelRepository.findByTidAndCode(tenantId, documentId).orElse(null);
        if (model == null) {
            return;
        }
        List<AttributeDefEntity> rows =
                attributeDefRepository.findByTenantIdAndDocumentId(tenantId, documentId);
        rows.sort(SCHEMA_TREE_ORDER);
        ArrayNode payload = objectMapper.createArrayNode();
        for (AttributeDefEntity e : rows) {
            ObjectNode item = payload.addObject();
            item.put("varCode", e.getVarCode());
            item.put("varName", e.getVarName());
            item.put("varPath", e.getVarPath());
            item.put("varType", e.getVarType());
            item.put("varDataType", e.getVarDataType());
            item.put("varValue", e.getVarValue() != null ? e.getVarValue() : "");
            item.put("varNr", e.getVarOrd() != null ? e.getVarOrd().toString() : "0");
            if (e.getVarList() == null) {
                item.putNull("varList");
            } else {
                item.put("varList", e.getVarList());
            }
            if (e.getVarFormat() == null) {
                item.putNull("format");
            } else {
                item.put("format", e.getVarFormat());
            }
            if (e.getVarExample() == null) {
                item.putNull("example");
            } else {
                item.put("example", e.getVarExample());
            }
            item.put("isSystem", e.isSystem());
            item.put("defaultState", AttributeDefaultState.normalize(e.getDefaultState()));
            String masterDocumentId = blankToNull(e.getMasterDocumentId());
            if (masterDocumentId == null) {
                item.putNull("masterDocumentId");
            } else {
                item.put("masterDocumentId", masterDocumentId);
            }
        }
        try {
            model.setSchemaJson(objectMapper.writeValueAsString(payload));
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("Failed to serialize schema_json for " + documentId, ex);
        }
        contractModelRepository.save(model);
    }

    private void rebuildTenantSchemaJson(Long tenantId) {
        if (tenantId == null) {
            return;
        }
        for (ContractModelEntity model : contractModelRepository.findByTid(tenantId)) {
            if (model.getCode() != null) {
                rebuildSchemaJson(tenantId, model.getCode());
            }
        }
    }

    /**
     * Узел записи: сначала {@code varCode}, если по {@code id} в этом документе строки нет
     * (локальный индекс дерева). Совпадение {@code id} в документе сохраняет переименование кода.
     */
    private AttributeDefEntity requireSchemaNode(Long tenantId, String documentId, LobVar lobVar) {
        if (lobVar.getId() != null) {
            AttributeDefEntity byId = attributeDefRepository.findById(lobVar.getId()).orElse(null);
            if (byId != null && tenantId.equals(byId.getTenantId()) && documentId.equals(byId.getDocumentId())) {
                return byId;
            }
        }
        String varCode = blankToNull(lobVar.getVarCode());
        if (varCode != null) {
            return attributeDefRepository
                    .findByTenantIdAndDocumentIdAndVarCode(tenantId, documentId, varCode)
                    .orElseThrow(() -> new NotFoundException("Schema node not found: " + varCode));
        }
        if (lobVar.getId() != null) {
            throw new NotFoundException("Schema node not found: " + lobVar.getId());
        }
        throw new BadRequestException("id or varCode is required");
    }

    private Long resolveParentId(Long tenantId, String documentId, LobVar lobVar, Long selfId) {
        if (lobVar.getParent_id() != null) {
            if (selfId != null && selfId.equals(lobVar.getParent_id())) {
                throw new BadRequestException("parent_id cannot equal id");
            }
            assertNodeInSchema(lobVar.getParent_id(), tenantId, documentId);
            return lobVar.getParent_id();
        }
        return null;
    }

    private AttributeDefEntity toMetadataEntity(LobVar v) {
        AttributeDefEntity e = new AttributeDefEntity();
        e.setId(v.getId());
        e.setParentId(v.getParent_id());
        e.setVarCode(v.getVarCode());
        e.setVarName(v.getVarName());
        e.setVarPath(v.getVarPath() != null ? v.getVarPath() : "");
        e.setVarOrd(parseVarOrd(v.getVarNr()));
        e.setVarType(v.getVarType());
        e.setVarDataType(varDataTypeToDb(v.getVarDataType()));
        e.setVarValue(v.getVarValue());
        e.setVarList(v.getVarList());
        e.setVarFormat(v.getFormat());
        e.setVarExample(v.getExample());
        e.setSystem(v.getIsSystem());
        e.setDefaultState(AttributeDefaultState.normalize(v.getDefaultState()));
        e.setMasterDocumentId(blankToNull(v.getMasterDocumentId()));
        return e;
    }

    private static void applyLobVarToEntity(LobVar v, AttributeDefEntity e) {
        e.setParentId(v.getParent_id());
        e.setVarCode(v.getVarCode());
        e.setVarName(v.getVarName());
        String path = v.getVarPath();
        e.setVarPath(path != null && !path.isBlank() ? path : "");
        e.setVarOrd(parseVarOrd(v.getVarNr()));
        e.setVarType(v.getVarType());
        e.setVarDataType(varDataTypeToDb(v.getVarDataType()));
        e.setVarValue(v.getVarValue());
        e.setVarList(v.getVarList());
        e.setVarFormat(normalizeVarFormat(v.getFormat()));
        e.setVarExample(normalizeVarExample(v.getExample()));
        e.setSystem(v.getIsSystem());
        e.setDefaultState(AttributeDefaultState.normalize(v.getDefaultState()));
        e.setMasterDocumentId(normalizeMasterDocumentId(v.getVarType(), v.getMasterDocumentId()));
    }

    /** {@code varPath} обязателен только для {@code IN}. */
    private static void requireVarPathForIn(String varType, String varPath, String varCode) {
        if ("IN".equalsIgnoreCase(varType) && (varPath == null || varPath.isBlank())) {
            throw new BadRequestException("varPath cannot be empty for IN attribute " + varCode);
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String normalizeVarFormat(String format) {
        String value = blankToNull(format);
        if (value != null && value.length() > 100) {
            throw new BadRequestException("format max length is 100");
        }
        return value;
    }

    private static String normalizeVarExample(String example) {
        String value = blankToNull(example);
        if (value != null && value.length() > 100) {
            throw new BadRequestException("example max length is 100");
        }
        return value;
    }

    /**
     * {@code masterDocumentId} допустим только для {@code OBJECT}; иначе 400.
     * Пустая строка нормализуется в {@code null}.
     */
    private static String normalizeMasterDocumentId(String varType, String masterDocumentId) {
        String md = blankToNull(masterDocumentId);
        if (md == null) {
            return null;
        }
        if (!"OBJECT".equalsIgnoreCase(varType != null ? varType.trim() : "")) {
            throw new BadRequestException("masterDocumentId allowed only for OBJECT");
        }
        if (md.length() > 30) {
            throw new BadRequestException("masterDocumentId max length is 30");
        }
        return md;
    }

    private static boolean sameStr(String a, String b) {
        String x = a == null || a.isBlank() ? "" : a.trim();
        String y = b == null || b.isBlank() ? "" : b.trim();
        return x.equals(y);
    }

    private static String normalizeJsonPath(String path) {
        if (path == null) {
            return "";
        }
        String p = path.trim();
        if (p.isEmpty() || "*".equals(p)) {
            return "";
        }
        return p;
    }

    private static String joinJsonPath(String base, String relative) {
        String b = normalizeJsonPath(base);
        String r = normalizeJsonPath(relative);
        if (b.isEmpty()) {
            return r;
        }
        if (r.isEmpty()) {
            return b;
        }
        return b + "." + r;
    }

    /**
     * Родитель копии в дереве embedding: корень мастера → сам embedding;
     * иначе узел с {@code var_path = embedding.varPath + '.' + masterParent.varPath}.
     */
    private Long resolveEmbeddingParentId(AttributeDefEntity embedding, AttributeDefEntity masterNode) {
        if (masterNode.getParentId() == null) {
            return embedding.getId();
        }
        AttributeDefEntity masterParent = attributeDefRepository.findById(masterNode.getParentId()).orElse(null);
        if (masterParent == null) {
            return null;
        }
        if (masterParent.getParentId() == null) {
            return embedding.getId();
        }
        String targetPath = joinJsonPath(embedding.getVarPath(), masterParent.getVarPath());
        if (targetPath.isEmpty()) {
            return embedding.getId();
        }
        List<AttributeDefEntity> docRows = attributeDefRepository.findByTenantIdAndDocumentId(
                embedding.getTenantId(), embedding.getDocumentId());
        for (AttributeDefEntity row : docRows) {
            if (targetPath.equals(normalizeJsonPath(row.getVarPath()))
                    || targetPath.equals(row.getVarPath() != null ? row.getVarPath().trim() : "")) {
                return row.getId();
            }
        }
        return null;
    }

    private AttributeDefEntity buildConsumerCopy(
            AttributeDefEntity master, AttributeDefEntity embedding, Long parentId) {
        AttributeDefEntity copy = new AttributeDefEntity();
        copy.setTenantId(embedding.getTenantId());
        copy.setDocumentId(embedding.getDocumentId());
        copy.setParentId(parentId);
        copy.setVarCode(master.getVarCode());
        copy.setVarName(master.getVarName());
        copy.setVarPath(joinJsonPath(embedding.getVarPath(), master.getVarPath()));
        copy.setVarOrd(master.getVarOrd() != null ? master.getVarOrd() : 0L);
        copy.setVarType(master.getVarType());
        copy.setVarDataType(master.getVarDataType());
        copy.setVarValue(master.getVarValue());
        copy.setVarList(master.getVarList());
        copy.setVarFormat(master.getVarFormat());
        copy.setVarExample(master.getVarExample());
        copy.setSystem(master.isSystem());
        copy.setDefaultState(AttributeDefaultState.normalize(master.getDefaultState()));
        copy.setMasterDocumentId(null);
        return copy;
    }

    /** Копии мастер-атрибута во все документы, где есть OBJECT с {@code master_document_id = masterDoc}. */
    private void propagateMasterAttributeAdd(Long tenantId, String masterDoc, AttributeDefEntity master) {
        List<AttributeDefEntity> embeddings =
                attributeDefRepository.findByTenantIdAndMasterDocumentId(tenantId, masterDoc);
        if (embeddings.isEmpty()) {
            return;
        }
        LobService lobs = lobService.getObject();
        for (AttributeDefEntity embedding : embeddings) {
            if (masterDoc.equals(embedding.getDocumentId())) {
                // stub внутри другого мастер-документа (например PARTY.addresses → ADDRESS) — тоже копируем
            }
            if (attributeDefRepository.existsByTenantIdAndDocumentIdAndVarCode(
                    tenantId, embedding.getDocumentId(), master.getVarCode())) {
                continue;
            }
            Long parentId = resolveEmbeddingParentId(embedding, master);
            if (parentId == null) {
                continue;
            }
            AttributeDefEntity copy = buildConsumerCopy(master, embedding, parentId);
            AttributeDefEntity saved = attributeDefRepository.save(copy);
            lobs.appendSchemaAttributeAsDeleted(tenantId, toLobVar(saved));
        }
    }

    /** {@code node} лежит в поддереве {@code ancestorId} (включая сам ancestor). */
    private boolean isUnderAncestor(AttributeDefEntity node, Long ancestorId) {
        if (node == null || ancestorId == null) {
            return false;
        }
        AttributeDefEntity cur = node;
        int guard = 0;
        while (cur != null && guard++ < 1000) {
            if (ancestorId.equals(cur.getId())) {
                return true;
            }
            if (cur.getParentId() == null) {
                return false;
            }
            cur = attributeDefRepository.findById(cur.getParentId()).orElse(null);
        }
        return false;
    }

    private void propagateMasterAttributeUpdate(
            Long tenantId, String masterDoc, AttributeDefEntity master, String previousVarCode) {
        List<AttributeDefEntity> embeddings =
                attributeDefRepository.findByTenantIdAndMasterDocumentId(tenantId, masterDoc);
        if (embeddings.isEmpty()) {
            return;
        }
        String lookupCode = blankToNull(previousVarCode) != null ? previousVarCode.trim() : master.getVarCode();
        LobService lobs = lobService.getObject();
        Set<Long> updatedIds = new HashSet<>();
        for (AttributeDefEntity embedding : embeddings) {
            var copyOpt = attributeDefRepository.findByTenantIdAndDocumentIdAndVarCode(
                    tenantId, embedding.getDocumentId(), lookupCode);
            if (copyOpt.isEmpty() && !lookupCode.equals(master.getVarCode())) {
                copyOpt = attributeDefRepository.findByTenantIdAndDocumentIdAndVarCode(
                        tenantId, embedding.getDocumentId(), master.getVarCode());
            }
            copyOpt.ifPresent(copy -> {
                        if (!isUnderAncestor(copy, embedding.getId())) {
                            return;
                        }
                        if (!updatedIds.add(copy.getId())) {
                            return;
                        }
                        String copyOldCode = copy.getVarCode();
                        if (!sameStr(copyOldCode, master.getVarCode())
                                && attributeDefRepository.existsByTenantIdAndDocumentIdAndVarCode(
                                        tenantId, copy.getDocumentId(), master.getVarCode())) {
                            return;
                        }
                        Long parentId = resolveEmbeddingParentId(embedding, master);
                        if (parentId != null) {
                            copy.setParentId(parentId);
                        }
                        copy.setVarCode(master.getVarCode());
                        copy.setVarName(master.getVarName());
                        copy.setVarPath(joinJsonPath(embedding.getVarPath(), master.getVarPath()));
                        copy.setVarOrd(master.getVarOrd() != null ? master.getVarOrd() : 0L);
                        copy.setVarType(master.getVarType());
                        copy.setVarDataType(master.getVarDataType());
                        copy.setVarValue(master.getVarValue());
                        copy.setVarList(master.getVarList());
                        copy.setVarFormat(master.getVarFormat());
                        copy.setVarExample(master.getVarExample());
                        copy.setSystem(master.isSystem());
                        copy.setDefaultState(AttributeDefaultState.normalize(master.getDefaultState()));
                        AttributeDefEntity saved = attributeDefRepository.save(copy);
                        lobs.syncSchemaAttributeUpdate(tenantId, toLobVar(saved), copyOldCode);
                    });
        }
    }

    private void propagateMasterAttributeDelete(Long tenantId, String masterDoc, String varCode) {
        List<AttributeDefEntity> embeddings =
                attributeDefRepository.findByTenantIdAndMasterDocumentId(tenantId, masterDoc);
        if (embeddings.isEmpty() || varCode == null || varCode.isBlank()) {
            return;
        }
        Set<Long> deletedIds = new HashSet<>();
        for (AttributeDefEntity embedding : embeddings) {
            attributeDefRepository
                    .findByTenantIdAndDocumentIdAndVarCode(tenantId, embedding.getDocumentId(), varCode)
                    .ifPresent(copy -> {
                        if (!isUnderAncestor(copy, embedding.getId())) {
                            return;
                        }
                        if (!deletedIds.add(copy.getId())) {
                            return;
                        }
                        if (attributeDefRepository.existsByParentIdAndTenantIdAndDocumentId(
                                copy.getId(), tenantId, copy.getDocumentId())) {
                            return;
                        }
                        entityManager.createNativeQuery("""
                                DELETE FROM mt_attribute_def
                                WHERE id = :id AND tenant_id = :tid AND document_id = :docId
                                """)
                                .setParameter("id", copy.getId())
                                .setParameter("tid", tenantId)
                                .setParameter("docId", copy.getDocumentId())
                                .executeUpdate();
                    });
        }
    }

    @Override
    @Transactional
    public void newTenantCreated(Long tid) {
        if (tid == null) {
            throw new BadRequestException("Tenant id cannot be null");
        }

        final Long templateTid = 1L;

        List<ContractModelEntity> templateModels = contractModelRepository.findByTid(templateTid);
        for (ContractModelEntity templateModel : templateModels) {
            ContractModelEntity newModel = new ContractModelEntity();
            newModel.setTid(tid);
            newModel.setCode(templateModel.getCode());
            newModel.setName(templateModel.getName());
            contractModelRepository.save(newModel);
        }

        List<AttributeDefEntity> templateAttrs = attributeDefRepository.findByTenantId(templateTid);
        if (templateAttrs.isEmpty()) {
            rebuildTenantSchemaJson(tid);
            return;
        }

        Map<Long, List<AttributeDefEntity>> childrenByParent = new HashMap<>();
        List<AttributeDefEntity> roots = new ArrayList<>();
        for (AttributeDefEntity a : templateAttrs) {
            if (a.getParentId() == null) {
                roots.add(a);
            } else {
                childrenByParent.computeIfAbsent(a.getParentId(), k -> new ArrayList<>()).add(a);
            }
        }

        ArrayDeque<AttributeDefEntity> queue = new ArrayDeque<>(roots);
        List<AttributeDefEntity> bfsOrder = new ArrayList<>();
        while (!queue.isEmpty()) {
            AttributeDefEntity node = queue.removeFirst();
            bfsOrder.add(node);
            List<AttributeDefEntity> ch = childrenByParent.get(node.getId());
            if (ch != null) {
                queue.addAll(ch);
            }
        }
        Set<Long> seenIds = new HashSet<>();
        for (AttributeDefEntity x : bfsOrder) {
            seenIds.add(x.getId());
        }
        for (AttributeDefEntity a : templateAttrs) {
            if (seenIds.add(a.getId())) {
                bfsOrder.add(a);
            }
        }

        Map<Long, Long> oldToNewId = new HashMap<>();
        for (AttributeDefEntity t : bfsOrder) {
            Long newParentId = t.getParentId() == null ? null : oldToNewId.get(t.getParentId());
            AttributeDefEntity n = copyAttributeForTenant(t, tid, newParentId);
            AttributeDefEntity saved = attributeDefRepository.save(n);
            oldToNewId.put(t.getId(), saved.getId());
        }
        rebuildTenantSchemaJson(tid);
    }

    private static AttributeDefEntity copyAttributeForTenant(AttributeDefEntity t, Long newTid, Long newParentId) {
        AttributeDefEntity n = new AttributeDefEntity();
        n.setTenantId(newTid);
        n.setDocumentId(t.getDocumentId());
        n.setParentId(newParentId);
        n.setVarCode(t.getVarCode());
        n.setVarName(t.getVarName());
        n.setVarPath(t.getVarPath());
        n.setVarOrd(t.getVarOrd() != null ? t.getVarOrd() : 0L);
        n.setVarType(t.getVarType());
        n.setVarDataType(t.getVarDataType());
        n.setVarValue(t.getVarValue());
        n.setVarList(t.getVarList());
        n.setVarFormat(t.getVarFormat());
        n.setVarExample(t.getVarExample());
        n.setSystem(t.isSystem());
        n.setDefaultState(AttributeDefaultState.normalize(t.getDefaultState()));
        n.setMasterDocumentId(blankToNull(t.getMasterDocumentId()));
        return n;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ContractModelDto> listContractModels(Long tenantId) {
        AuthenticatedUser user = getCurrentUser();
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.LIST);

        return contractModelRepository.findByTid(tenantId).stream()
                .sorted(Comparator
                        .comparing((ContractModelEntity m) -> m.getName() != null ? m.getName() : "", String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(m -> m.getCode() != null ? m.getCode() : "", String.CASE_INSENSITIVE_ORDER))
                .map(m -> new ContractModelDto(m.getId(), m.getCode(), m.getName()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<LobVar> getAttributes(Long tenantId, String contractCode) {
        AuthenticatedUser user = getCurrentUser();
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.LIST);

        return loadSchemaAttributes(tenantId, contractCode);
    }

    @Override
    @Transactional(readOnly = true)
    public String getAttributesMetadataJson(Long tenantId, String contractCode) {
        AuthenticatedUser user = getCurrentUser();
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.LIST);

        List<AttributeDefEntity> rows = loadSchemaAttributes(tenantId, contractCode).stream()
                .map(this::toMetadataEntity)
                .collect(Collectors.toList());

        // OBJECT нужны только чтобы отличить листья IN (есть ли дети в дереве схемы)
        rows.removeIf(row -> {
            String t = row.getVarType();
            return t == null || (!t.equals("IN") && !t.equals("OBJECT"));
        });

        ObjectNode document = buildMetadataDocumentByJsonPath(rows, null);
        try {
            return objectMapper.writeValueAsString(document);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("Failed to serialize attributes schema JSON", ex);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public String getAttributesMetadataJson(Long tenantId, String contractCode, Map<String, String> varValues) {
        AuthenticatedUser user = getCurrentUser();

        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.LIST);

        List<AttributeDefEntity> rows = loadSchemaAttributes(tenantId, contractCode).stream()
                .map(this::toMetadataEntity)
                .collect(Collectors.toList());

        rows.removeIf(row -> {
            String t = row.getVarType();
            return t == null || (!t.equals("IN") && !t.equals("OBJECT"));
        });

        Map<String, String> vals = varValues != null ? varValues : Map.of();
        ObjectNode document = buildMetadataDocumentByJsonPath(rows, vals);
        try {
            return objectMapper.writeValueAsString(document);
        } catch (JsonProcessingException ex) {
            throw new RuntimeException("Failed to serialize attributes schema JSON", ex);
        }
    }

    @Override
    @Transactional
    public void addAttribute(Long tenantId, String contractCode, LobVar lobVar) {
        AuthenticatedUser user = getCurrentUser();
        String documentId = contractCode;
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.MANAGE);

        if (lobVar == null) {
            throw new BadRequestException("Body is required");
        }
        validateCode(lobVar.getVarCode(), "Attribute");
        if (lobVar.getVarName() == null || lobVar.getVarName().isBlank()) {
            throw new BadRequestException("varName cannot be empty");
        }
        if (lobVar.getVarType() == null || lobVar.getVarType().isBlank()) {
            throw new BadRequestException("varType cannot be empty");
        }
        requireVarPathForIn(lobVar.getVarType(), lobVar.getVarPath(), lobVar.getVarCode());
        normalizeMasterDocumentId(lobVar.getVarType(), lobVar.getMasterDocumentId());

        Long parentId = resolveParentId(tenantId, documentId, lobVar, null);
        lobVar.setParent_id(parentId);

        AttributeDefEntity e = new AttributeDefEntity();
        e.setTenantId(tenantId);
        e.setDocumentId(documentId);
        applyLobVarToEntity(lobVar, e);
        AttributeDefEntity saved = attributeDefRepository.save(e);
        lobVar.setId(saved.getId());
        lobVar.setParent_id(saved.getParentId());

        lobService.getObject().appendSchemaAttributeAsDeleted(tenantId, lobVar);
        propagateMasterAttributeAdd(tenantId, documentId, saved);
        rebuildTenantSchemaJson(tenantId);
    }

    @Override
    @Transactional
    public void updateAttribute(Long tenantId, String contractCode, LobVar lobVar) {
        AuthenticatedUser user = getCurrentUser();
        String documentId = contractCode;
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.MANAGE);

        if (lobVar == null) {
            throw new BadRequestException("Body is required");
        }
        AttributeDefEntity e = requireSchemaNode(tenantId, documentId, lobVar);
        Long parentId = resolveParentId(tenantId, documentId, lobVar, e.getId());
        lobVar.setId(e.getId());
        lobVar.setParent_id(parentId);

        validateCode(lobVar.getVarCode(), "Attribute");
        if (lobVar.getVarName() == null || lobVar.getVarName().isBlank()) {
            throw new BadRequestException("varName cannot be empty");
        }
        if (lobVar.getVarType() == null || lobVar.getVarType().isBlank()) {
            throw new BadRequestException("varType cannot be empty");
        }
        requireVarPathForIn(lobVar.getVarType(), lobVar.getVarPath(), lobVar.getVarCode());

        String previousVarCode = e.getVarCode();
        if (!sameStr(previousVarCode, lobVar.getVarCode())
                && attributeDefRepository.existsByTenantIdAndDocumentIdAndVarCode(
                        tenantId, documentId, lobVar.getVarCode().trim())) {
            throw new BadRequestException("Attribute varCode already exists: " + lobVar.getVarCode().trim());
        }
        applyLobVarToEntity(lobVar, e);
        AttributeDefEntity saved = attributeDefRepository.save(e);
        lobService.getObject().syncSchemaAttributeUpdate(tenantId, toLobVar(saved), previousVarCode);
        propagateMasterAttributeUpdate(tenantId, documentId, saved, previousVarCode);
        rebuildTenantSchemaJson(tenantId);
    }

    @Override
    public Long nextId() {
        return attributeDefRepository.nextId();
    }

    @Override
    @Transactional
    public void deleteAttribute(Long tenantId, String contractCode, LobVar lobVar) {
        AuthenticatedUser user = getCurrentUser();
        String documentId = contractCode;
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.MANAGE);

        if (lobVar == null) {
            throw new BadRequestException("Body is required");
        }
        AttributeDefEntity existing = requireSchemaNode(tenantId, documentId, lobVar);
        Long nodeId = existing.getId();

        if (attributeDefRepository.existsByParentIdAndTenantIdAndDocumentId(
                nodeId, tenantId, documentId)) {
            throw new BadRequestException(
                    "Сначала удалите дочерние атрибуты: у узла " + existing.getVarCode() + " есть потомки");
        }

        String deletedVarCode = existing.getVarCode();
        propagateMasterAttributeDelete(tenantId, documentId, deletedVarCode);

        int n = entityManager.createNativeQuery("""
                DELETE FROM mt_attribute_def
                WHERE id = :rootId AND tenant_id = :tid AND document_id = :docId
                """)
                .setParameter("rootId", nodeId)
                .setParameter("tid", tenantId)
                .setParameter("docId", documentId)
                .executeUpdate();
        if (n == 0) {
            throw new NotFoundException("Schema node not found: " + deletedVarCode);
        }

        lobService.getObject().syncSchemaAttributeDelete(tenantId, deletedVarCode);
        entityManager.flush();
        entityManager.clear();
        rebuildTenantSchemaJson(tenantId);
    }

    @Override
    @Transactional(readOnly = true)
    public ContractSchemaExportDto exportContractSchema(Long tenantId, String contractCode) {
        AuthenticatedUser user = getCurrentUser();
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.LIST);

        if (contractCode == null || contractCode.isBlank()) {
            throw new BadRequestException("contractCode is required");
        }
        String documentId = contractCode.trim();
        ContractModelEntity model = contractModelRepository.findByTidAndCode(tenantId, documentId)
                .orElseThrow(() -> new NotFoundException("Contract model not found: " + documentId));

        List<AttributeDefEntity> rows = attributeDefRepository
                .findByTenantIdAndDocumentId(tenantId, documentId);
        rows.sort(SCHEMA_TREE_ORDER);
        return new ContractSchemaExportDto(model.getCode(), model.getName(), buildSchemaTree(rows));
    }

    @Override
    @Transactional
    public ContractSchemaExportDto importContractSchema(Long tenantId, ContractSchemaExportDto payload) {
        AuthenticatedUser user = getCurrentUser();
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.MANAGE);

        if (payload == null) {
            throw new BadRequestException("Body is required");
        }
        if (payload.getCode() == null || payload.getCode().isBlank()) {
            throw new BadRequestException("code is required");
        }
        String documentId = payload.getCode().trim();
        if (documentId.length() > 30) {
            throw new BadRequestException("code max length is 30");
        }
        String modelName = payload.getName() != null && !payload.getName().isBlank()
                ? payload.getName().trim()
                : documentId;

        ContractModelEntity model = contractModelRepository.findByTidAndCode(tenantId, documentId)
                .orElseGet(() -> {
                    ContractModelEntity created = new ContractModelEntity();
                    created.setTid(tenantId);
                    created.setCode(documentId);
                    return created;
                });
        model.setName(modelName);
        contractModelRepository.save(model);

        // FK parent_id → себя: сначала обнуляем связи, потом удаляем документ целиком
        entityManager.createNativeQuery("""
                UPDATE mt_attribute_def
                SET parent_id = NULL
                WHERE tenant_id = :tid AND document_id = :docId
                """)
                .setParameter("tid", tenantId)
                .setParameter("docId", documentId)
                .executeUpdate();
        entityManager.createNativeQuery("""
                DELETE FROM mt_attribute_def
                WHERE tenant_id = :tid AND document_id = :docId
                """)
                .setParameter("tid", tenantId)
                .setParameter("docId", documentId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        List<ContractSchemaNodeDto> roots =
                payload.getAttributes() != null ? payload.getAttributes() : List.of();
        for (ContractSchemaNodeDto root : roots) {
            if (root != null) {
                insertSchemaNode(tenantId, documentId, null, root);
            }
        }

        rebuildTenantSchemaJson(tenantId);
        return exportContractSchema(tenantId, documentId);
    }

    /** Плоский список → дерево с {@code children} (без id/parent_id в JSON). */
    private static List<ContractSchemaNodeDto> buildSchemaTree(List<AttributeDefEntity> rows) {
        Map<Long, ContractSchemaNodeDto> byId = new HashMap<>();
        Map<Long, Long> parentById = new HashMap<>();
        for (AttributeDefEntity e : rows) {
            byId.put(e.getId(), toSchemaNode(e));
            parentById.put(e.getId(), e.getParentId());
        }
        List<ContractSchemaNodeDto> roots = new ArrayList<>();
        for (AttributeDefEntity e : rows) {
            ContractSchemaNodeDto node = byId.get(e.getId());
            Long parentId = parentById.get(e.getId());
            if (parentId == null) {
                roots.add(node);
            } else {
                ContractSchemaNodeDto parent = byId.get(parentId);
                if (parent != null) {
                    parent.getChildren().add(node);
                } else {
                    roots.add(node);
                }
            }
        }
        return roots;
    }

    private static ContractSchemaNodeDto toSchemaNode(AttributeDefEntity e) {
        ContractSchemaNodeDto n = new ContractSchemaNodeDto();
        n.setVarCode(e.getVarCode());
        n.setVarName(e.getVarName());
        n.setVarPath(e.getVarPath());
        n.setVarType(e.getVarType());
        n.setVarDataType(VarDataType.parse(e.getVarDataType()));
        n.setVarValue(e.getVarValue() != null ? e.getVarValue() : "");
        n.setVarNr(e.getVarOrd() != null ? e.getVarOrd().toString() : null);
        n.setVarList(e.getVarList());
        n.setFormat(e.getVarFormat());
        n.setExample(e.getVarExample());
        n.setIsSystem(e.isSystem());
        n.setDefaultState(AttributeDefaultState.normalize(e.getDefaultState()));
        n.setMasterDocumentId(blankToNull(e.getMasterDocumentId()));
        return n;
    }

    /**
     * Вставка узла и детей. {@code id} не берётся из JSON — генерируется sequence при {@code save}.
     */
    private void insertSchemaNode(
            Long tenantId, String documentId, Long parentId, ContractSchemaNodeDto node) {
        validateCode(node.getVarCode(), "Attribute");
        if (node.getVarName() == null || node.getVarName().isBlank()) {
            throw new BadRequestException("varName cannot be empty for " + node.getVarCode());
        }
        if (node.getVarType() == null || node.getVarType().isBlank()) {
            throw new BadRequestException("varType cannot be empty for " + node.getVarCode());
        }
        String varType = node.getVarType().trim();
        requireVarPathForIn(varType, node.getVarPath(), node.getVarCode());
        String masterDocumentId = normalizeMasterDocumentId(varType, node.getMasterDocumentId());
        String varPath = node.getVarPath();
        if (varPath == null || varPath.isBlank()) {
            varPath = "";
        }

        AttributeDefEntity e = new AttributeDefEntity();
        e.setTenantId(tenantId);
        e.setDocumentId(documentId);
        e.setParentId(parentId);
        e.setVarCode(node.getVarCode());
        e.setVarName(node.getVarName());
        e.setVarPath(varPath);
        e.setVarOrd(parseVarOrd(node.getVarNr()));
        e.setVarType(varType);
        e.setVarDataType(varDataTypeToDb(node.getVarDataType()));
        e.setVarValue(node.getVarValue());
        e.setVarList(node.getVarList());
        e.setVarFormat(normalizeVarFormat(node.getFormat()));
        e.setVarExample(normalizeVarExample(node.getExample()));
        e.setSystem(node.getIsSystem());
        e.setDefaultState(AttributeDefaultState.normalize(node.getDefaultState()));
        e.setMasterDocumentId(masterDocumentId);
        AttributeDefEntity saved = attributeDefRepository.save(e);

        List<ContractSchemaNodeDto> children = node.getChildren();
        if (children != null) {
            for (ContractSchemaNodeDto child : children) {
                if (child != null) {
                    insertSchemaNode(tenantId, documentId, saved.getId(), child);
                }
            }
        }
    }

    @Override
    @Transactional
    public int push2Lobs(Long tenantId) {
        AuthenticatedUser user = getCurrentUser();
        authorizationService.check(user, AuthZ.ResourceType.TENANT, null, tenantId, AuthZ.Action.MANAGE);

        LobService lobs = lobService.getObject();
        int updated = 0;
        for (LobModel summary : lobs.listActiveSummaries(tenantId)) {
            if (summary == null || summary.getId() == null) {
                continue;
            }
            lobs.reloadSchema(tenantId, summary.getId());
            updated++;
        }
        return updated;
    }
}
