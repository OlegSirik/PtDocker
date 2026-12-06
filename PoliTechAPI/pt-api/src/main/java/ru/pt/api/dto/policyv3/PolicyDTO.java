package ru.pt.api.dto.policyv3;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import ru.pt.api.dto.commission.CommissionDto;
import ru.pt.api.dto.addon.PolicyAddOnDto;
import ru.pt.api.dto.policy.PolicyJsonSupport;
import ru.pt.domain.process.document.ProcessList;

import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

/**
 * JSON-модель договора INSURANCE_CONTRACT (wire format v3, API / storage).
 * Только для десериализации/сериализации JSON до маппинга в {@link ru.pt.api.dto.policy.StdPolicy}.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonIgnoreProperties(ignoreUnknown = true)
public class PolicyDTO {

    @JsonProperty("publicId")
    private String publicId;

    @JsonProperty("draftId")
    private String draftId;

    @JsonProperty("productCode")
    private String productCode;

    @JsonProperty("productName")
    private String productName;

    @JsonProperty("waitingPeriod")
    private String waitingPeriod;

    @JsonProperty("policyTerm")
    private String policyTerm;

    @JsonProperty("startDate")
    private ZonedDateTime startDate;

    @JsonProperty("endDate")
    private ZonedDateTime endDate;

    @JsonProperty("issueDate")
    private ZonedDateTime issueDate;

    @JsonProperty("installmentType")
    private String installmentType;

    @JsonProperty("insuredObjects")
    private List<InsuredObject> insuredObjects;

    private Map<String, Object> additionalAttributes = new HashMap<>();

    @JsonProperty("premium")
    private BigDecimal premium;

    @JsonProperty("policyNumber")
    private String policyNumber;

    @JsonProperty("productVersion")
    private Long productVersion;

    @JsonProperty("id")
    private Long id;

    @JsonProperty("statusCode")
    private String statusCode;

    private ProcessList processList;

    private CommissionDto commission;
    private List<Installment> installments;
    private List<PolicyAddOnDto> options;

    private Insurer insurer;

    @JsonProperty("policyHolder")
    private PolicyHolder policyHolder;

    @JsonProperty("subjects")
    private List<Subject> subjects;

    public PolicyDTO() {
        this.additionalAttributes = new HashMap<>();
    }

    public PolicyDTO(String draftId, String productCode, String waitingPeriod, String policyTerm,
                  ZonedDateTime startDate, ZonedDateTime endDate, ZonedDateTime issueDate,
                  String installmentType,
                  List<InsuredObject> insuredObjects) {
        this();
        this.draftId = draftId;
        this.productCode = productCode;
        this.waitingPeriod = waitingPeriod;
        this.policyTerm = policyTerm;
        this.startDate = startDate;
        this.endDate = endDate;
        this.issueDate = issueDate;
        this.installmentType = installmentType;
        this.insuredObjects = insuredObjects;
    }

    public static PolicyDTO fromJson(String json) {
        return PolicyJsonSupport.fromJson(json);
    }

    public String getDraftId() {
        return draftId;
    }

    public void setDraftId(String draftId) {
        this.draftId = draftId;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getWaitingPeriod() {
        return waitingPeriod;
    }

    public void setWaitingPeriod(String waitingPeriod) {
        this.waitingPeriod = waitingPeriod;
    }

    public String getPolicyTerm() {
        return policyTerm;
    }

    public void setPolicyTerm(String policyTerm) {
        this.policyTerm = policyTerm;
    }

    public ZonedDateTime getStartDate() {
        return startDate;
    }

    public void setStartDate(ZonedDateTime startDate) {
        this.startDate = startDate;
    }

    public ZonedDateTime getEndDate() {
        return endDate;
    }

    public void setEndDate(ZonedDateTime endDate) {
        this.endDate = endDate;
    }

    public ZonedDateTime getIssueDate() {
        return issueDate;
    }

    public void setIssueDate(ZonedDateTime issueDate) {
        this.issueDate = issueDate;
    }

    public String getInstallmentType() {
        return installmentType;
    }

    public void setInstallmentType(String installmentType) {
        this.installmentType = installmentType;
    }

    public List<InsuredObject> getInsuredObjects() {
        return insuredObjects;
    }

    public void setInsuredObjects(List<InsuredObject> insuredObjects) {
        this.insuredObjects = insuredObjects;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    @JsonIgnore
    public Map<String, Object> getAdditionalAttributes() {
        return additionalAttributes;
    }

    public void setAdditionalAttributes(Map<String, Object> additionalAttributes) {
        this.additionalAttributes = additionalAttributes;
    }

    @JsonAnySetter
    public void setAdditionalAttribute(String key, Object value) {
        if (additionalAttributes == null) {
            additionalAttributes = new HashMap<>();
        }
        additionalAttributes.put(key, value);
    }

    @JsonAnyGetter
    public Map<String, Object> getAdditionalAttributesForJson() {
        if (additionalAttributes == null) {
            additionalAttributes = new HashMap<>();
        }
        return additionalAttributes;
    }

    public BigDecimal getPremium() {
        return premium;
    }

    public void setPremium(BigDecimal premium) {
        this.premium = premium;
    }

    public String getPolicyNumber() {
        return policyNumber;
    }

    public void setPolicyNumber(String policyNumber) {
        this.policyNumber = policyNumber;
    }

    public Long getProductVersion() {
        return productVersion;
    }

    public void setProductVersion(Long productVersion) {
        this.productVersion = productVersion;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getStatusCode() {
        return statusCode;
    }

    public void setStatusCode(String statusCode) {
        this.statusCode = statusCode;
    }

    public ProcessList getProcessList() {
        return processList;
    }

    public void setProcessList(ProcessList processList) {
        this.processList = processList;
    }

    public CommissionDto getCommission() {
        return this.commission;
    }

    public void setCommission(CommissionDto commission) {
        this.commission = commission;
    }

    public List<PolicyAddOnDto> getOptions() {
        return this.options;
    }

    public void setOptions(List<PolicyAddOnDto> options) {
        this.options = options;
    }

    public void setPublicId(String publicId) {
        this.publicId = publicId;
    }

    public String getPublicId() {
        return this.publicId;
    }

    public Insurer getInsurer() {
        return this.insurer;
    }

    public void setInsurer(Insurer insurer) {
        this.insurer = insurer;
    }

    public PolicyHolder getPolicyHolder() {
        return this.policyHolder;
    }

    public void setPolicyHolder(PolicyHolder policyHolder) {
        this.policyHolder = policyHolder;
    }

    public List<Subject> getSubjects() {
        return subjects;
    }

    public void setSubjects(List<Subject> subjects) {
        this.subjects = subjects;
    }

    public List<Installment> getInstallments() {
        return this.installments;
    }

    public void setInstallments(List<Installment> installments) {
        this.installments = installments;
    }
}
