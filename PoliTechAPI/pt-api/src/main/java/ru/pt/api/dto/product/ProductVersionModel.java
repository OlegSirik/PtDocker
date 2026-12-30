package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import ru.pt.api.dto.numbers.NumberGeneratorDescription;
import ru.pt.api.dto.rules.RuleDto;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductVersionModel {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("lob")
    private String lob;

    @JsonProperty("code")
    private String code;

    @JsonProperty("name")
    private String name;

    /** Semantic product description used for finding similar products. */
    @JsonProperty("semanticDescription")
    private ProductSemanticDescription semanticDescription;

    /** pt_insurance_company.id; опционально */
    @JsonProperty("insCompanyId")
    private Long insCompanyId;

    @JsonProperty("versionNo")
    private Long versionNo;

    @JsonProperty("versionStatus")
    private String versionStatus;

    /** Optimistic lock ({@code pt_product_versions.lock_version}). Not stored inside product JSON column. */
    @JsonProperty("lockVersion")
    private Long lockVersion;

    @JsonProperty("phType")
    private String phType;

    @JsonProperty("ioType")
    private String ioType;

    @JsonProperty("waitingPeriod")
    private PeriodRule waitingPeriod;

    @JsonProperty("policyTerm")
    private PeriodRule policyTerm;

    @JsonProperty("vars")
    private List<PvVar> vars;

    @JsonProperty("quoteValidator")
    private List<ValidatorRule> quoteValidator;

    @JsonProperty("saveValidator")
    private List<ValidatorRule> saveValidator;

    @JsonProperty("packages")
    private List<PvPackage> packages;

    @JsonProperty("numberGenerator")
    private NumberGeneratorDescription numberGeneratorDescription;

    @JsonProperty("rules")
    private PvProductRules rules;

    /** CEL rules from pt_rules for product / LOB / tenant scope (not persisted in product JSON). */
    @JsonProperty("celRules")
    private List<RuleDto> celRules;

    /**
     * Optional LK form page id ({@code pt_policy_forms.page_id}, global catalog {@code tid = 1}).
     */
    @JsonProperty("policyFormPageId")
    private String policyFormPageId;

    /**
     * Allowed payment methods for the product (codes from refdict {@code paymentType} /
     * {@link ru.pt.api.dto.payment.PaymentMethod}). Optional; multi-select.
     */
    @JsonProperty("paymentTypeCode")
    private List<String> paymentTypeCode;

    /**
     * Allowed installment types for the product (codes from refdict {@code installmentType}).
     * Optional; multi-select.
     */
    @JsonProperty("installmentTypeCode")
    private List<String> installmentTypeCode;

    /**
     * Allowed contract currencies for the product (codes from refdict {@code contractCurrencyCode}).
     * Optional; multi-select.
     */
    @JsonProperty("contractCurrencyCode")
    private List<String> contractCurrencyCode;

    /**
     * Allowed payment currencies for the product (codes from refdict {@code currencyCode}).
     * Optional; multi-select.
     */
    @JsonProperty("paymentCurrencyCode")
    private List<String> paymentCurrencyCode;

    /**
     * Allowed insured-object currencies for the product (codes from refdict {@code currencyCode}).
     * Optional; multi-select.
     */
    @JsonProperty("insuredObjectCurrencyCodes")
    private List<String> insuredObjectCurrencyCodes;

    /**
     * Semantic description of the product.
     * Используется при сравнении продуктов и выборе похожего для создания нового через ИИ агента
     * {
        "summary": "Страхование мобильных телефонов от повреждений",
        "insuredObject": "Мобильный телефон Xiaomi",
        "coverages": [
            "Разбитие экрана",
            "Возгорание батареи"
        ],
        "features": [
            "Тариф зависит от возраста страхователя",
            "Премия рассчитывается от стоимости телефона"
        ]
    }
     */
    @JsonProperty("semanticDescription")
    private ProductSemanticDescription semanticDescription;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getLob() {
        return lob;
    }

    public void setLob(String lob) {
        this.lob = lob;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ProductSemanticDescription getSemanticDescription() {
        return semanticDescription;
    }

    public void setSemanticDescription(ProductSemanticDescription semanticDescription) {
        this.semanticDescription = semanticDescription;
    }

    public Long getInsCompanyId() {
        return insCompanyId;
    }

    public void setInsCompanyId(Long insCompanyId) {
        this.insCompanyId = insCompanyId;
    }

    public List<PvPackage> getPackages() {
        return packages;
    }

    public void setPackages(List<PvPackage> packages) {
        this.packages = packages;
    }

    public Long getVersionNo() {
        return versionNo;
    }

    public void setVersionNo(Long versionNo) {
        this.versionNo = versionNo;
    }

    public PeriodRule getPolicyTerm() {
        return policyTerm;
    }

    public void setPolicyTerm(PeriodRule policyTerm) {
        this.policyTerm = policyTerm;
    }

    public List<ValidatorRule> getSaveValidator() {
        return saveValidator;
    }

    public void setSaveValidator(List<ValidatorRule> saveValidator) {
        this.saveValidator = saveValidator;
    }

    public String getVersionStatus() {
        return versionStatus;
    }

    public void setVersionStatus(String versionStatus) {
        this.versionStatus = versionStatus;
    }

    public Long getLockVersion() {
        return lockVersion;
    }

    public void setLockVersion(Long lockVersion) {
        this.lockVersion = lockVersion;
    }

    public List<ValidatorRule> getQuoteValidator() {
        return quoteValidator;
    }

    public void setQuoteValidator(List<ValidatorRule> quoteValidator) {
        this.quoteValidator = quoteValidator;
    }

    public PeriodRule getWaitingPeriod() {
        return waitingPeriod;
    }

    public void setWaitingPeriod(PeriodRule waitingPeriod) {
        this.waitingPeriod = waitingPeriod;
    }

    public NumberGeneratorDescription getNumberGeneratorDescription() {
        return numberGeneratorDescription;
    }

    public void setNumberGeneratorDescription(NumberGeneratorDescription numberGeneratorDescription) {
        this.numberGeneratorDescription = numberGeneratorDescription;
    }

    public List<PvVar> getVars() {
        return vars;
    }

    public void setVars(List<PvVar> vars) {
        this.vars = vars;
    }

    public String getPhType() {
        return this.phType;
    }

    public void setPhType(String phType) {
        this.phType = phType;
    }

    public String getIoType() {
        return this.ioType;
    }

    public void setIoType(String ioType) {
        this.ioType = ioType;
    }

    public PvProductRules getRules() {
        return this.rules;
    }

    public void setRules(PvProductRules rules) {
        this.rules = rules;
    }

    public List<RuleDto> getCelRules() {
        return celRules;
    }

    public void setCelRules(List<RuleDto> celRules) {
        this.celRules = celRules;
    }

    public String getPolicyFormPageId() {
        return policyFormPageId;
    }

    public void setPolicyFormPageId(String policyFormPageId) {
        this.policyFormPageId = policyFormPageId;
    }

    public List<String> getPaymentTypeCode() {
        return paymentTypeCode;
    }

    public void setPaymentTypeCode(List<String> paymentTypeCode) {
        this.paymentTypeCode = paymentTypeCode;
    }

    public List<String> getInstallmentTypeCode() {
        return installmentTypeCode;
    }

    public void setInstallmentTypeCode(List<String> installmentTypeCode) {
        this.installmentTypeCode = installmentTypeCode;
    }

    public List<String> getContractCurrencyCode() {
        return contractCurrencyCode;
    }

    public void setContractCurrencyCode(List<String> contractCurrencyCode) {
        this.contractCurrencyCode = contractCurrencyCode;
    }

    public List<String> getPaymentCurrencyCode() {
        return paymentCurrencyCode;
    }

    public void setPaymentCurrencyCode(List<String> paymentCurrencyCode) {
        this.paymentCurrencyCode = paymentCurrencyCode;
    }

    public List<String> getInsuredObjectCurrencyCodes() {
        return insuredObjectCurrencyCodes;
    }

    public void setInsuredObjectCurrencyCodes(List<String> insuredObjectCurrencyCodes) {
        this.insuredObjectCurrencyCodes = insuredObjectCurrencyCodes;
    }

    public ProductSemanticDescription getSemanticDescription() {
        return semanticDescription;
    }

    public void setSemanticDescription(ProductSemanticDescription semanticDescription) {
        this.semanticDescription = semanticDescription;
    }

}