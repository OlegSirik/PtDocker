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
import ru.pt.files.template.TextDocumentView;
import ru.pt.domain.process.document.ProcessList;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZonedDateTime;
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
     * Обогащение договора: term*, ages на страхователе, grossUpFactor, gender flags.
     * Пишет в object-модель (JSON).
     */
    public void enrichContractData(StdPolicy policy) {
        if (!(policy instanceof InsuranceContractPolicy)) {
            return;
        }

        PolicyDTO dto = InsuranceContractPolicy.requireDto(policy);
        applyPolicyTermAttrs(dto);
        applyGrossUpFactor(dto, policy);

        PolicyHolder policyHolder = dto.getPolicyHolder();
        if (policyHolder != null) {
            Map<String, Object> holderAttrs = policyHolder.getAdditionalAttributes();
            if (holderAttrs == null) {
                holderAttrs = new HashMap<>();
                policyHolder.setAdditionalAttributes(holderAttrs);
            }
            Map<String, Object> holderPerson = ensurePersonAttrs(holderAttrs);
            applyAgeAttrs(holderPerson, policy.getIssueDate(), policy.getStartDate(), policy.getEndDate());
        }
    }

    /**
     * Обогащение объекта страхования: ages, travelRoutes/Timetable.
     * Пишет в object-модель (JSON).
     */
    public void enrichInsuredObjectData(StdPolicy policy, ru.pt.api.dto.policy.InsuredObject insuredObject) {
        if (insuredObject == null) {
            return;
        }
        Map<String, Object> ioAttrs = insuredObject.getAdditionalAttributes();
        if (ioAttrs == null) {
            ioAttrs = new HashMap<>();
            insuredObject.setAdditionalAttributes(ioAttrs);
        }
        Map<String, Object> ioPerson = ensurePersonAttrs(ioAttrs);
        applyAgeAttrs(ioPerson, policy.getIssueDate(), policy.getStartDate(), policy.getEndDate());
        applyTravelPrintAttrs(ioAttrs);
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
    private Map<String, Object> ensurePersonAttrs(Map<String, Object> holderAttrs) {
        Object person = holderAttrs.get("person");
        if (person instanceof Map<?, ?> personMap) {
            return (Map<String, Object>) personMap;
        }
        Map<String, Object> created = new HashMap<>();
        holderAttrs.put("person", created);
        return created;
    }

    private void applyAgeAttrs(
            Map<String, Object> personAttrs,
            ZonedDateTime issueDate,
            ZonedDateTime startDate,
            ZonedDateTime endDate) {
        LocalDate birthDate = parseDate(personAttrs.get("birthDate"));
        if (birthDate == null) {
            personAttrs.put("ageAtIssueDate", "");
            personAttrs.put("ageAtStartDate", "");
            personAttrs.put("ageAtEndDate", "");
            return;
        }

        BigDecimal issueAge = ageAtDate(birthDate, issueDate);
        BigDecimal startAge = ageAtDate(birthDate, startDate);
        BigDecimal endAge = ageAtDate(birthDate, endDate);

        personAttrs.put("ageAtIssueDate", issueAge != null ? issueAge : "");
        personAttrs.put("ageAtStartDate", startAge != null ? startAge : "");
        personAttrs.put("ageAtEndDate", endAge != null ? endAge : "");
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
            ioAttrs.put("travelRoutes", "");
            ioAttrs.put("travelTimetable", "");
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
