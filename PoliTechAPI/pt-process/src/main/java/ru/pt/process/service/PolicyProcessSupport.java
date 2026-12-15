package ru.pt.process.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ru.pt.api.dto.commission.CommissionAction;
import ru.pt.api.dto.commission.CommissionDto;
import ru.pt.api.dto.errors.ErrorConstants;
import ru.pt.api.dto.errors.ErrorModel;
import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.exception.NotFoundException;
import ru.pt.api.dto.exception.UnprocessableEntityException;
import ru.pt.api.dto.policy.Commission;
import ru.pt.api.dto.policy.InsuranceContractPolicy;
import ru.pt.api.dto.policy.PolicyDtoMapper;
import ru.pt.api.dto.policy.StdPolicy;
import ru.pt.api.dto.policy.StdPolicyFormat;
import ru.pt.api.dto.product.InsuranceCompanyDto;
import ru.pt.api.dto.product.PvVar;
import ru.pt.api.dto.product.ProductVersionModel;
import ru.pt.api.mapper.InsurerMapper;
import ru.pt.api.security.AuthenticatedUser;
import ru.pt.api.service.commission.CommissionService;
import ru.pt.api.service.policy.StdPolicyFactory;
import ru.pt.api.service.product.InsCompanyService;
import ru.pt.api.service.product.ProductService;
import ru.pt.domain.model.CalculatorContext;
import ru.pt.api.dto.policyv3.PolicyDTO;
import ru.pt.api.dto.policyv3.PolicyHolder;
import ru.pt.api.dto.policyv3.Subject;
import ru.pt.api.dto.policyv3.SubjectRole;
import ru.pt.files.template.TextDocumentView;
import ru.pt.domain.process.document.ProcessList;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Общие шаги quote/save: parse, продукт, metadata, vars, commission, digests.
 */
@Component
public class PolicyProcessSupport {

    private static final Logger logger = LoggerFactory.getLogger(PolicyProcessSupport.class);

    private final StdPolicyFactory stdPolicyFactory;
    private final ProductService productService;
    private final PreProcessService preProcessService;
    private final InsCompanyService insCompanyService;
    private final CommissionService commissionService;
    private final TextDocumentView textDocumentView;

    public PolicyProcessSupport(
            StdPolicyFactory stdPolicyFactory,
            ProductService productService,
            PreProcessService preProcessService,
            InsCompanyService insCompanyService,
            CommissionService commissionService,
            TextDocumentView textDocumentView) {
        this.stdPolicyFactory = stdPolicyFactory;
        this.productService = productService;
        this.preProcessService = preProcessService;
        this.insCompanyService = insCompanyService;
        this.commissionService = commissionService;
        this.textDocumentView = textDocumentView;
    }

    public String requireDataScope(AuthenticatedUser user) {
        String dataScope = user.getDataScope();
        if (dataScope == null || dataScope.isEmpty()) {
            throw new UnprocessableEntityException(new ErrorModel(
                    0, "Data scope is not set", "Calculator", "dataScope=null", "dataScope"));
        }
        return dataScope;
    }

    public StdPolicy parsePolicy(String json, String requestFieldName) {
        try {
            return stdPolicyFactory.build(StdPolicyFormat.INSURANCE_CONTRACT, json);
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            logger.error("Invalid policy JSON: {}", e.getMessage(), e);
            throw new BadRequestException(ErrorConstants.createErrorModel(
                    400,
                    ErrorConstants.invalidJsonFormat(requestFieldName),
                    ErrorConstants.DOMAIN_POLICY,
                    ErrorConstants.REASON_INVALID_FORMAT,
                    requestFieldName));
        }
    }

    public ProductVersionModel loadProduct(Long tenantId, String productCode, String dataScope) {
        try {
            ProductVersionModel product = productService.getProductByCode(
                    tenantId, productCode, "DEV".equals(dataScope));
            logger.debug("Product fetched. productCode={}, productId={}, versionNo={}",
                    productCode, product.getId(), product.getVersionNo());
            return product;
        } catch (NotFoundException e) {
            logger.warn("Invalid product code: {}", productCode);
            throw new UnprocessableEntityException(ErrorConstants.createErrorModel(
                    422,
                    ErrorConstants.productNotFound(productCode),
                    ErrorConstants.DOMAIN_PRODUCT,
                    ErrorConstants.REASON_NOT_FOUND,
                    "productCode"));
        }
    }

    public void applyProductMetadata(Long tenantId, StdPolicy policy, ProductVersionModel product) {
        try {
            preProcessService.applyProductMetadata(policy, product);

            InsuranceCompanyDto insCompany = loadInsurer(tenantId, product);
            attachInsurer(policy, insCompany);
    
        } catch (Exception e) {
            String productCode = product.getCode();
            logger.error("Error applying product metadata for productCode={}: {}", productCode, e.getMessage(), e);
            throw new UnprocessableEntityException(ErrorConstants.createErrorModel(
                    422,
                    String.format("Error applying product metadata for productCode '%s': %s", productCode, e.getMessage()),
                    ErrorConstants.DOMAIN_PRODUCT,
                    ErrorConstants.REASON_INTERNAL_ERROR,
                    "productCode"));
        }
    }

    public InsuranceCompanyDto loadInsurer(Long tenantId, ProductVersionModel product) {
        return insCompanyService.get(tenantId, product.getInsCompanyId());
    }

    public void attachInsurer(StdPolicy policy, InsuranceCompanyDto insCompany) {
        policy.setInsurer(InsurerMapper.fromInsuranceCompany(insCompany));
    }

    public Commission resolveCommission(StdPolicy policy) {
        return policy.getCommission() != null ? policy.getCommission() : new Commission();
    }

    public void validateRequestedCommission(
            StdPolicy policy,
            Commission commission,
            AuthenticatedUser user,
            ProductVersionModel product) {
        if (commission == null || commission.getRequestedCommissionRate() == null) {
            return;
        }
        commissionService.checkRequestedCommissionRate(
                commission.getRequestedCommissionRate(),
                user.getAccountId(),
                product.getId(),
                CommissionAction.SALE);
        if (policy.getCommission() != null) {
            policy.getCommission().setAppliedCommissionRate(commission.getRequestedCommissionRate());
        }
    }

    public void normalizeForProcess(StdPolicy policy, ProcessList processList, String dataScope) {
        preProcessService.normalizePolicy(policy, processList, dataScope);
    }

    public CalculatorContext initVarContext(StdPolicy policy, ProductVersionModel product) {
        enrichContractData(policy);
        policy.setVars(product);
        CalculatorContext varCtx = policy.asCalculatorContext();
        applyEnrichedVarsToContext(varCtx, policy, null);
        return varCtx;
    }

    /**
     * Обогащение договора: parties, term*, ages на страхователе, grossUpFactor.
     * Пишет в object-модель (JSON).
     */
    public void enrichContractData(StdPolicy policy) {
        if (!(policy instanceof InsuranceContractPolicy)) {
            return;
        }

        PolicyDTO dto = InsuranceContractPolicy.requireDto(policy);
        enrichContractParties(policy);
        applyPolicyTermAttrs(dto);
        applyGrossUpFactor(dto, policy);

        PolicyHolder policyHolder = dto.getPolicyHolder();
        if (policyHolder != null) {
            Map<String, Object> holderAttrs = policyHolder.getAdditionalAttributes();
            if (holderAttrs != null) {
                applyAgeAttrsToPerson(holderAttrs, policy.getIssueDate(), policy.getStartDate(), policy.getEndDate());
            }
        }
    }

    /**
     * Страхователь: partyId=PH, без masterPartyId.
     * Subjects: валидация/нормализация ссылок на PH.
     */
    public void enrichContractParties(StdPolicy policy) {
        if (!(policy instanceof InsuranceContractPolicy)) {
            return;
        }
        PolicyDTO dto = InsuranceContractPolicy.requireDto(policy);

        PolicyHolder policyHolder = dto.getPolicyHolder();
        if (policyHolder == null) {
            policyHolder = new PolicyHolder();
            dto.setPolicyHolder(policyHolder);
        }
        Map<String, Object> holderParty = ensurePartyMap(policyHolder);
        setPartyId(holderParty, "PH");
        clearMasterPartyId(holderParty);

        List<Subject> subjects = dto.getSubjects();
        if (subjects == null || subjects.isEmpty()) {
            return;
        }

        int masterPhCount = 0;
        Subject masterPhSubject = null;
        for (Subject subject : subjects) {
            if (subject == null) {
                continue;
            }
            Map<String, Object> party = getPartyMap(subject);
            String masterPartyId = getMasterPartyId(party);
            boolean linksToPh = "PH".equals(masterPartyId);
            String partyId = getPartyId(party);
            // После нормализации subject с masterPartyId=PH получает partyId/role PH;
            // повторный enrich (per-IO + finalVarCtx) не должен это отклонять.
            if ("PH".equals(partyId) && !linksToPh) {
                throw new BadRequestException("subjects: partyId=PH запрещён");
            }
            if (hasRole(subject, "PH") && !linksToPh) {
                throw new BadRequestException("subjects: роль PH запрещена");
            }
            if (masterPartyId != null && !masterPartyId.isEmpty() && !linksToPh) {
                throw new BadRequestException("subjects: masterPartyId должен быть пустым или PH");
            }
            if (linksToPh) {
                masterPhCount++;
                masterPhSubject = subject;
            }
        }
        if (masterPhCount > 1) {
            throw new BadRequestException("subjects: несколько ссылок masterPartyId=PH");
        }
        if (masterPhCount == 1 && masterPhSubject != null) {
            Map<String, Object> party = ensurePartyMap(masterPhSubject);
            setPartyId(party, "PH");
            if (!hasRole(masterPhSubject, "PH")) {
                addRole(masterPhSubject, "PH");
            }
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getPartyMap(Subject subject) {
        Map<String, Object> attrs = subject.getAdditionalAttributes();
        if (attrs == null) {
            return null;
        }
        Object party = attrs.get("party");
        if (party instanceof Map<?, ?> partyMap) {
            return (Map<String, Object>) partyMap;
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> ensurePartyMap(PolicyHolder holder) {
        Map<String, Object> attrs = holder.getAdditionalAttributes();
        if (attrs == null) {
            attrs = new HashMap<>();
            holder.setAdditionalAttributes(attrs);
        }
        Object party = attrs.get("party");
        if (party instanceof Map<?, ?> partyMap) {
            return (Map<String, Object>) partyMap;
        }
        Map<String, Object> created = new HashMap<>();
        attrs.put("party", created);
        return created;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> ensurePartyMap(Subject subject) {
        Map<String, Object> attrs = subject.getAdditionalAttributes();
        if (attrs == null) {
            attrs = new HashMap<>();
            subject.setAdditionalAttributes(attrs);
        }
        Object party = attrs.get("party");
        if (party instanceof Map<?, ?> partyMap) {
            return (Map<String, Object>) partyMap;
        }
        Map<String, Object> created = new HashMap<>();
        attrs.put("party", created);
        return created;
    }

    private String getPartyId(Map<String, Object> party) {
        if (party == null) {
            return null;
        }
        Object value = party.get("partyId");
        return value == null ? null : value.toString().trim();
    }

    private void setPartyId(Map<String, Object> party, String partyId) {
        party.put("partyId", partyId);
    }

    private String getMasterPartyId(Map<String, Object> party) {
        if (party == null) {
            return null;
        }
        Object value = party.get("masterPartyId");
        if (value == null) {
            return null;
        }
        return value.toString().trim();
    }

    private void clearMasterPartyId(Map<String, Object> party) {
        party.remove("masterPartyId");
    }

    private boolean hasRole(Subject subject, String role) {
        if (subject == null || subject.getRoles() == null) {
            return false;
        }
        for (SubjectRole r : subject.getRoles()) {
            if (r != null && role.equals(r.getRole())) {
                return true;
            }
        }
        return false;
    }

    private void addRole(Subject subject, String role) {
        List<SubjectRole> roles = subject.getRoles();
        if (roles == null) {
            roles = new ArrayList<>();
            subject.setRoles(roles);
        }
        roles.add(new SubjectRole(role));
    }

    /**
     * Обогащение объекта страхования: parties, ages, travelRoutes/Timetable.
     * Пишет в object-модель (JSON).
     */
    public void enrichInsuredObjectData(StdPolicy policy, ru.pt.api.dto.policy.InsuredObject insuredObject) {
        if (insuredObject == null) {
            return;
        }
        enrichInsuredObjectParties(policy, insuredObject);
        Map<String, Object> ioAttrs = insuredObject.getAdditionalAttributes();
        if (ioAttrs == null) {
            ioAttrs = new HashMap<>();
            insuredObject.setAdditionalAttributes(ioAttrs);
        }
        applyAgeAttrsToPerson(ioAttrs, policy.getIssueDate(), policy.getStartDate(), policy.getEndDate());
        pruneEmptyIoPartyWhenNoPerson(ioAttrs);
        applyTravelPrintAttrs(ioAttrs);
    }

    /**
     * IO party/subjects: partyId=IO, опционально копия с PH при masterPartyId=PH,
     * нормализация subjects и группировка по partyId.
     */
    public void enrichInsuredObjectParties(StdPolicy policy, ru.pt.api.dto.policy.InsuredObject insuredObject) {
        if (insuredObject == null) {
            return;
        }
        Map<String, Object> ioAttrs = insuredObject.getAdditionalAttributes();
        if (ioAttrs == null) {
            ioAttrs = new HashMap<>();
            insuredObject.setAdditionalAttributes(ioAttrs);
        }

        List<Subject> subjects = readIoSubjects(ioAttrs);
        boolean hadSubjects = subjects != null && !subjects.isEmpty();
        if (hadSubjects) {
            validateIoSubjectsInput(subjects);
        }

        Map<String, Object> ioParty = ensurePartyMap(ioAttrs);
        String partyId = getPartyId(ioParty);
        if (partyId != null && !partyId.isEmpty() && !"IO".equals(partyId)) {
            throw new BadRequestException("insuredObject: partyId должен быть пустым или IO");
        }
        setPartyId(ioParty, "IO");

        String masterPartyId = getMasterPartyId(ioParty);
        if (masterPartyId != null && !masterPartyId.isEmpty() && !"PH".equals(masterPartyId)) {
            throw new BadRequestException("insuredObject: masterPartyId должен быть пустым или PH");
        }

        if ("PH".equals(masterPartyId)) {
            copyPolicyHolderToInsuredObject(policy, insuredObject, hadSubjects, subjects);
            ioAttrs = insuredObject.getAdditionalAttributes();
            subjects = readIoSubjects(ioAttrs);
        }

        if (subjects != null && !subjects.isEmpty()) {
            normalizeIoSubjects(subjects);
            subjects = mergeIoSubjectsByPartyId(subjects);
            writeIoSubjects(ioAttrs, subjects);
        }
    }

    private void validateIoSubjectsInput(List<Subject> subjects) {
        for (Subject subject : subjects) {
            if (subject == null) {
                continue;
            }
            Map<String, Object> party = getPartyMap(subject);
            String master = getMasterPartyId(party);
            boolean linksToPh = "PH".equals(master);
            boolean linksToIo = "IO".equals(master);
            String partyId = getPartyId(party);
            // Идемпотентность: после normalize partyId/role PH|IO допустимы при matching masterPartyId.
            if (("PH".equals(partyId) && !linksToPh) || ("IO".equals(partyId) && !linksToIo)) {
                throw new BadRequestException("insuredObject.subjects: partyId=PH/IO запрещён");
            }
            if (hasRole(subject, "PH") && !linksToPh && !linksToIo) {
                throw new BadRequestException("insuredObject.subjects: роль PH запрещена");
            }
            //if (hasRole(subject, "IO") && !linksToPh && !linksToIo) {
            //    throw new BadRequestException("insuredObject.subjects: роль PH/IO запрещена");
            //}
        }
    }

    private void normalizeIoSubjects(List<Subject> subjects) {
        for (Subject subject : subjects) {
            if (subject == null) {
                continue;
            }
            Map<String, Object> party = getPartyMap(subject);
            String partyId = getPartyId(party);
            String master = getMasterPartyId(party);
            boolean linksToPh = "PH".equals(master);
            boolean linksToIo = "IO".equals(master);
            if (("PH".equals(partyId) && !linksToPh) || ("IO".equals(partyId) && !linksToIo)) {
                throw new BadRequestException("insuredObject.subjects: partyId=PH/IO запрещён");
            }
            if (linksToIo) {
                Map<String, Object> ensured = ensurePartyMap(subject);
                setPartyId(ensured, "IO");
                if (!hasRole(subject, "IO")) {
                    addRole(subject, "IO");
                }
            }
            if (linksToPh) {
                Map<String, Object> ensured = ensurePartyMap(subject);
                setPartyId(ensured, "PH");
                if (!hasRole(subject, "PH")) {
                    addRole(subject, "PH");
                }
            }
        }
    }

    private List<Subject> mergeIoSubjectsByPartyId(List<Subject> subjects) {
        Map<String, Subject> merged = new java.util.LinkedHashMap<>();
        List<Subject> withoutPartyId = new ArrayList<>();
        for (Subject subject : subjects) {
            if (subject == null) {
                continue;
            }
            String partyId = getPartyId(getPartyMap(subject));
            if (partyId == null || partyId.isEmpty()) {
                withoutPartyId.add(subject);
                continue;
            }
            Subject existing = merged.get(partyId);
            if (existing == null) {
                merged.put(partyId, subject);
                continue;
            }
            mergeSubjectRoles(existing, subject);
        }
        List<Subject> result = new ArrayList<>(merged.values());
        result.addAll(withoutPartyId);
        return result;
    }

    private void mergeSubjectRoles(Subject target, Subject source) {
        if (source.getRoles() == null) {
            return;
        }
        for (SubjectRole role : source.getRoles()) {
            if (role == null || role.getRole() == null || role.getRole().isBlank()) {
                continue;
            }
            if (!hasRole(target, role.getRole())) {
                addRole(target, role.getRole());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void copyPolicyHolderToInsuredObject(
            StdPolicy policy,
            ru.pt.api.dto.policy.InsuredObject insuredObject,
            boolean hadSubjects,
            List<Subject> previousSubjects) {
        PolicyHolder holder = null;
        if (policy instanceof InsuranceContractPolicy) {
            holder = InsuranceContractPolicy.requireDto(policy).getPolicyHolder();
        }
        Map<String, Object> attrs = insuredObject.getAdditionalAttributes();
        if (attrs == null) {
            attrs = new HashMap<>();
            insuredObject.setAdditionalAttributes(attrs);
        }
        // Снимок party после шагов 1–3 (partyId=IO, masterPartyId=PH).
        Map<String, Object> partyCopy = deepCopyMap(ensurePartyMap(attrs));
        setPartyId(partyCopy, "IO");
        partyCopy.put("masterPartyId", "PH");

        Map<String, Object> copied = new HashMap<>();
        if (holder != null && holder.getAdditionalAttributes() != null) {
            copied = deepCopyMap(holder.getAdditionalAttributes());
        }
        copied.put("party", partyCopy);

        if (hadSubjects) {
            List<Subject> nextSubjects = new ArrayList<>();
            if (previousSubjects != null) {
                for (Subject s : previousSubjects) {
                    if (s != null) {
                        nextSubjects.add(s);
                    }
                }
            }
            nextSubjects.add(newIoLinkSubject());
            writeIoSubjects(copied, nextSubjects);
        } else {
            copied.remove("subjects");
        }
        insuredObject.setAdditionalAttributes(copied);
    }

    private Subject newIoLinkSubject() {
        Subject subject = new Subject();
        Map<String, Object> party = new HashMap<>();
        party.put("masterPartyId", "IO");
        subject.setAdditionalAttribute("party", party);
        subject.setRoles(new ArrayList<>());
        addRole(subject, "PH");
        addRole(subject, "IO");
        return subject;
    }

    @SuppressWarnings("unchecked")
    private List<Subject> readIoSubjects(Map<String, Object> ioAttrs) {
        Object raw = ioAttrs.get("subjects");
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return new ArrayList<>();
        }
        List<Subject> result = new ArrayList<>();
        for (Object item : list) {
            if (item instanceof Subject subject) {
                result.add(subject);
            } else if (item instanceof Map<?, ?> map) {
                result.add(subjectFromMap((Map<String, Object>) map));
            }
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private Subject subjectFromMap(Map<String, Object> map) {
        Subject subject = new Subject();
        Object rolesRaw = map.get("roles");
        if (rolesRaw instanceof List<?> rolesList) {
            List<SubjectRole> roles = new ArrayList<>();
            for (Object roleItem : rolesList) {
                if (roleItem instanceof SubjectRole sr) {
                    roles.add(sr);
                } else if (roleItem instanceof Map<?, ?> roleMap) {
                    Object role = roleMap.get("role");
                    SubjectRole sr = new SubjectRole(role == null ? null : role.toString());
                    Object attrs = roleMap.get("attributes");
                    if (attrs instanceof Map<?, ?> attrsMap) {
                        sr.setAttributes((Map<String, Object>) attrsMap);
                    }
                    roles.add(sr);
                }
            }
            subject.setRoles(roles);
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if ("roles".equals(entry.getKey())) {
                continue;
            }
            subject.setAdditionalAttribute(entry.getKey(), entry.getValue());
        }
        return subject;
    }

    private void writeIoSubjects(Map<String, Object> ioAttrs, List<Subject> subjects) {
        List<Map<String, Object>> wire = new ArrayList<>();
        for (Subject subject : subjects) {
            if (subject == null) {
                continue;
            }
            Map<String, Object> item = new HashMap<>();
            if (subject.getAdditionalAttributes() != null) {
                item.putAll(subject.getAdditionalAttributes());
            }
            if (subject.getRoles() != null && !subject.getRoles().isEmpty()) {
                List<Map<String, Object>> roles = new ArrayList<>();
                for (SubjectRole role : subject.getRoles()) {
                    if (role == null) {
                        continue;
                    }
                    Map<String, Object> roleMap = new HashMap<>();
                    roleMap.put("role", role.getRole());
                    if (role.getAttributes() != null && !role.getAttributes().isEmpty()) {
                        roleMap.put("attributes", role.getAttributes());
                    }
                    roles.add(roleMap);
                }
                item.put("roles", roles);
            }
            wire.add(item);
        }
        ioAttrs.put("subjects", wire);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> ensurePartyMap(Map<String, Object> attrs) {
        Object party = attrs.get("party");
        if (party instanceof Map<?, ?> partyMap) {
            return (Map<String, Object>) partyMap;
        }
        Map<String, Object> created = new HashMap<>();
        attrs.put("party", created);
        return created;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> deepCopyMap(Map<String, Object> source) {
        Map<String, Object> copy = new HashMap<>();
        if (source == null) {
            return copy;
        }
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            copy.put(entry.getKey(), deepCopyValue(entry.getValue()));
        }
        return copy;
    }

    @SuppressWarnings("unchecked")
    private Object deepCopyValue(Object value) {
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> copy = new HashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), deepCopyValue(entry.getValue()));
            }
            return copy;
        }
        if (value instanceof List<?> list) {
            List<Object> copy = new ArrayList<>(list.size());
            for (Object item : list) {
                copy.add(deepCopyValue(item));
            }
            return copy;
        }
        return value;
    }

    /**
     * Кладёт уже посчитанные enrich-значения в varCtx (поверх jsonPath materialize).
     * Нужно для quote/save; при чтении из БД достаточно jsonPath IN.
     */
    public void applyEnrichedVarsToContext(
            CalculatorContext varCtx,
            StdPolicy policy,
            ru.pt.api.dto.policy.InsuredObject insuredObject) {
        if (varCtx == null || policy == null) {
            return;
        }
        if (policy instanceof InsuranceContractPolicy) {
            PolicyDTO dto = InsuranceContractPolicy.requireDto(policy);
            Map<String, Object> attrs = dto.getAdditionalAttributes();
            putCtxVar(varCtx, "pl_TermDays", attrs == null ? null : attrs.get("termDays"), true);
            putCtxVar(varCtx, "pl_TermMonths", attrs == null ? null : attrs.get("termMonths"), true);
            putCtxVar(varCtx, "pl_TermYears", attrs == null ? null : attrs.get("termYears"), true);
            putCtxVar(varCtx, "gross_up_factor", attrs == null ? null : attrs.get("grossUpFactor"), true);

            PolicyHolder holder = dto.getPolicyHolder();
            if (holder != null && holder.getAdditionalAttributes() != null) {
                Object person = holder.getAdditionalAttributes().get("person");
                if (person instanceof Map<?, ?> personMap) {
                    putCtxVar(varCtx, "ph_age_issue", personMap.get("ageAtIssueDate"), true);
                    putCtxVar(varCtx, "ph_age_start", personMap.get("ageAtStartDate"), true);
                    putCtxVar(varCtx, "ph_age_end", personMap.get("ageAtEndDate"), true);
                }
            }
        }

        if (insuredObject != null && insuredObject.getAdditionalAttributes() != null) {
            Map<String, Object> ioAttrs = insuredObject.getAdditionalAttributes();
            Object person = ioAttrs.get("person");
            if (person instanceof Map<?, ?> personMap) {
                putCtxVar(varCtx, "io_age_issue", personMap.get("ageAtIssueDate"), true);
                putCtxVar(varCtx, "io_age_start", personMap.get("ageAtStartDate"), true);
                putCtxVar(varCtx, "io_age_end", personMap.get("ageAtEndDate"), true);
            }
            putCtxVar(varCtx, "io_travelRoutes", ioAttrs.get("travelRoutes"), false);
            putCtxVar(varCtx, "io_travelTimetable", ioAttrs.get("travelTimetable"), false);
        }
    }

    private void putCtxVar(CalculatorContext varCtx, String code, Object value, boolean numeric) {
        Object normalized = normalizeDerivedValue(value, numeric);
        if (varCtx.getDefinition(code) == null) {
            varCtx.putDefinition(new ru.pt.domain.model.PvVarDefinition(
                    code,
                    null,
                    numeric
                            ? ru.pt.domain.model.PvVarDefinition.Type.NUMBER
                            : ru.pt.domain.model.PvVarDefinition.Type.STRING,
                    ru.pt.domain.model.PvVarDefinition.VarScope.DOMAIN,
                    ru.pt.domain.model.PvVarDefinition.VarSourceType.IN,
                    null));
        }
        varCtx.put(code, normalized);
    }

    private Object normalizeDerivedValue(Object value, boolean numeric) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            String trimmed = s.trim();
            if (trimmed.isEmpty()) {
                return null;
            }
            if (numeric) {
                try {
                    return new BigDecimal(trimmed);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return trimmed;
        }
        if (numeric && value instanceof Number n && !(value instanceof BigDecimal)) {
            return new BigDecimal(n.toString());
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    private void applyAgeAttrsToPerson(
            Map<String, Object> parentAttrs,
            ZonedDateTime issueDate,
            ZonedDateTime startDate,
            ZonedDateTime endDate) {
        Object person = parentAttrs.get("person");
        if (!(person instanceof Map<?, ?>)) {
            return;
        }
        Map<String, Object> personAttrs = (Map<String, Object>) person;
        LocalDate birthDate = parseDate(personAttrs.get("birthDate"));
        if (birthDate == null) {
            personAttrs.remove("ageAtIssueDate");
            personAttrs.remove("ageAtStartDate");
            personAttrs.remove("ageAtEndDate");
            if (personAttrs.isEmpty()) {
                parentAttrs.remove("person");
            }
            return;
        }

        putAgeAttr(personAttrs, "ageAtIssueDate", ageAtDate(birthDate, issueDate));
        putAgeAttr(personAttrs, "ageAtStartDate", ageAtDate(birthDate, startDate));
        putAgeAttr(personAttrs, "ageAtEndDate", ageAtDate(birthDate, endDate));
        if (personAttrs.isEmpty()) {
            parentAttrs.remove("person");
        }
    }

    /**
     * Если у IO нет person — убираем пустой party или служебный stub ({@code partyId=IO/PH} без masterPartyId).
     */
    private void pruneEmptyIoPartyWhenNoPerson(Map<String, Object> ioAttrs) {
        if (ioAttrs == null) {
            return;
        }
        Object party = ioAttrs.get("party");
        if (!(party instanceof Map<?, ?> partyMap)) {
            return;
        }
        if (hasPersonContent(ioAttrs)) {
            if (partyMap.isEmpty()) {
                ioAttrs.remove("party");
            }
            return;
        }
        if (partyMap.isEmpty() || isSyntheticOnlyParty(partyMap)) {
            ioAttrs.remove("party");
        }
    }

    private static boolean hasPersonContent(Map<String, Object> attrs) {
        Object person = attrs.get("person");
        return person instanceof Map<?, ?> personMap && !personMap.isEmpty();
    }

    private static boolean isSyntheticOnlyParty(Map<?, ?> party) {
        for (Object key : party.keySet()) {
            if (key == null) {
                continue;
            }
            String name = String.valueOf(key);
            if (!"partyId".equals(name) && !"masterPartyId".equals(name)) {
                return false;
            }
        }
        Object master = party.get("masterPartyId");
        if (master != null && !master.toString().isBlank()) {
            return false;
        }
        Object id = party.get("partyId");
        String partyId = id == null ? "" : id.toString().trim();
        return partyId.isEmpty() || "IO".equals(partyId) || "PH".equals(partyId);
    }

    private static void putAgeAttr(Map<String, Object> personAttrs, String key, BigDecimal age) {
        if (age != null) {
            personAttrs.put(key, age);
        } else {
            personAttrs.remove(key);
        }
    }

    private void applyGrossUpFactor(PolicyDTO dto, StdPolicy policy) {
        Map<String, Object> policyAttrs = dto.getAdditionalAttributes();
        if (policyAttrs == null) {
            policyAttrs = new HashMap<>();
            dto.setAdditionalAttributes(policyAttrs);
        }
        BigDecimal rate = null;
        if (policy.getCommission() != null) {
            rate = policy.getCommission().getAppliedCommissionRate();
            if (rate == null) {
                rate = policy.getCommission().getRequestedCommissionRate();
            }
        }
        policyAttrs.put("grossUpFactor", computeGrossUpFactor(rate));
    }

    private BigDecimal computeGrossUpFactor(BigDecimal appliedCommissionRate) {
        if (appliedCommissionRate == null) {
            return BigDecimal.ONE;
        }
        BigDecimal oneMinusRate = appliedCommissionRate.compareTo(BigDecimal.ONE) < 0
                ? BigDecimal.ONE.subtract(appliedCommissionRate)
                : BigDecimal.ONE.subtract(appliedCommissionRate.divide(
                        BigDecimal.valueOf(100), 10, java.math.RoundingMode.HALF_UP));
        if (oneMinusRate.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ONE;
        }
        return BigDecimal.ONE.divide(oneMinusRate, 10, java.math.RoundingMode.HALF_UP);
    }

    @SuppressWarnings("unchecked")
    private void applyTravelPrintAttrs(Map<String, Object> ioAttrs) {
        Object segmentsRaw = ioAttrs.get("travelSegments");
        if (!(segmentsRaw instanceof List<?> segments) || segments.isEmpty()) {
            ioAttrs.remove("travelRoutes");
            ioAttrs.remove("travelTimetable");
            return;
        }

        StringBuilder routes = new StringBuilder();
        StringBuilder timetable = new StringBuilder();
        for (Object segment : segments) {
            if (!(segment instanceof Map<?, ?> segMap)) {
                continue;
            }
            Map<String, Object> seg = (Map<String, Object>) segMap;
            String depCity = stringOrEmpty(seg.get("departureCity"));
            String arrCity = stringOrEmpty(seg.get("arrivalCity"));
            if (!depCity.isEmpty() || !arrCity.isEmpty()) {
                routes.append(depCity).append(" - ").append(arrCity).append("\n");
            }
            String depDate = stringOrEmpty(seg.get("departureDate"));
            String arrDate = stringOrEmpty(seg.get("arrivalDate"));
            if (!depDate.isEmpty() || !arrDate.isEmpty()) {
                timetable.append(depDate).append(" - ").append(arrDate).append("\n");
            }
        }
        ioAttrs.put("travelRoutes", routes.toString());
        ioAttrs.put("travelTimetable", timetable.toString());
    }

    private static String stringOrEmpty(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private void applyPolicyTermAttrs(PolicyDTO dto) {
        Map<String, Object> policyAttrs = dto.getAdditionalAttributes();
        if (policyAttrs == null) {
            policyAttrs = new HashMap<>();
            dto.setAdditionalAttributes(policyAttrs);
        }

        BigDecimal termDays = null;
        BigDecimal termMonths = null;
        BigDecimal termYears = null;

        ZonedDateTime startDate = dto.getStartDate();
        ZonedDateTime endDate = dto.getEndDate();
        if (startDate != null && endDate != null) {
            LocalDate start = startDate.toLocalDate();
            LocalDate end = endDate.toLocalDate();
            if (!end.isBefore(start)) {
                Period p = Period.between(start, end.plusDays(1));
                termYears = BigDecimal.valueOf(p.getYears());
                termMonths = BigDecimal.valueOf(p.getYears() * 12L + p.getMonths());
                termDays = BigDecimal.valueOf(java.time.temporal.ChronoUnit.DAYS.between(start, end));
            }
        }

        policyAttrs.put("termDays", termDays != null ? termDays : "");
        policyAttrs.put("termMonths", termMonths != null ? termMonths : "");
        policyAttrs.put("termYears", termYears != null ? termYears : "");
    }

    private LocalDate parseDate(Object raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.toString().trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return ZonedDateTime.parse(s).toLocalDate();
        } catch (Exception ignored) {
            try {
                return LocalDate.parse(s);
            } catch (Exception ignored2) {
                return null;
            }
        }
    }

    private BigDecimal ageAtDate(LocalDate birthDate, ZonedDateTime at) {
        if (birthDate == null || at == null) {
            return null;
        }
        LocalDate d = at.toLocalDate();
        if (d.isBefore(birthDate)) {
            return null;
        }
        return BigDecimal.valueOf(Period.between(birthDate, d).getYears());
    }

    public Commission calculateCommission(
            Commission commission,
            AuthenticatedUser user,
            ProductVersionModel product,
            BigDecimal premium) {
        CommissionDto calculated = commissionService.calculateCommission(
                commission.getRequestedCommissionRate(),
                user.getAccountId(),
                product.getId(),
                CommissionAction.SALE,
                premium);
        return PolicyDtoMapper.fromDto(calculated);
    }

    public void applyDigests(StdPolicy policy, CalculatorContext varCtx) {
        String phDigest = textDocumentView.get(varCtx, "ph_digest");
        String ioDigest = textDocumentView.get(varCtx, "io_digest");
        policy.getProcessList().setPhDigest(phDigest);
        policy.getProcessList().setIoDigest(ioDigest);
        
    }

    public void stripProcessListForProdResponse(StdPolicy policy, CalculatorContext varCtx) {
        if (policy.getProcessList() == null) {
            return;
        }
        if (ProcessList.PROD.equals(policy.getProcessList().getDataScope())) {
            policy.setProcessList(null);
        } else {
            policy.getProcessList().setVars(varCtx.getValues());
        }
    }

    public void assertPositivePremium(StdPolicy policy) {
        if (policy.getPremium() == null || policy.getPremium().compareTo(BigDecimal.ZERO) <= 0) {
            throw new UnprocessableEntityException(new ErrorModel(
                    0,
                    "Запрос не соответствует условиям тарифа.",
                    "Calculator",
                    "premium=0",
                    "premium"));
        }
    }

}
