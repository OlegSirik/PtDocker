package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class PvCover {

    @JsonProperty("code")
    private String code;

    /** Display name from LOB mpCovers; filled by product service on add/update cover (not client-supplied). */
    @JsonProperty("name")
    private String name;

    @JsonProperty("deductibles")
    private List<PvDeductible> deductibles;

    @JsonProperty("waitingPeriod")
    private String waitingPeriod;

    @JsonProperty("isMandatory")
    private Boolean isMandatory;

    @JsonProperty("coverageTerm")
    private String coverageTerm;

    /** NONE — пакетная формула, CALCULATED — расчетное. */
    @JsonProperty("sumInsuredMode")
    private String sumInsuredMode;

    /** NONE — пакетная формула, CALCULATED — расчетное. */
    @JsonProperty("premiumMode")
    private String premiumMode;

    /** NONE — нет, OPTIONAL — есть необязательная, MANDATORY — есть обязательная. */
    @JsonProperty("deductibleMode")
    private String deductibleMode;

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

    public List<PvDeductible> getDeductibles() {
        return deductibles;
    }

    public void setDeductibles(List<PvDeductible> deductibles) {
        this.deductibles = deductibles;
    }

    public String getWaitingPeriod() {
        return waitingPeriod;
    }

    public void setWaitingPeriod(String waitingPeriod) {
        this.waitingPeriod = waitingPeriod;
    }

    public Boolean getIsMandatory() {
        return isMandatory;
    }

    public void setIsMandatory(Boolean isMandatory) {
        this.isMandatory = isMandatory;
    }

    public String getCoverageTerm() {
        return coverageTerm;
    }

    public void setCoverageTerm(String coverageTerm) {
        this.coverageTerm = coverageTerm;
    }

    public String getSumInsuredMode() {
        return sumInsuredMode;
    }

    public void setSumInsuredMode(String sumInsuredMode) {
        this.sumInsuredMode = sumInsuredMode;
    }

    public String getPremiumMode() {
        return premiumMode;
    }

    public void setPremiumMode(String premiumMode) {
        this.premiumMode = premiumMode;
    }

    public String getDeductibleMode() {
        return deductibleMode;
    }

    public void setDeductibleMode(String deductibleMode) {
        this.deductibleMode = deductibleMode;
    }
}