package ru.pt.api.dto.policyv3;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonIgnoreProperties(ignoreUnknown = true)
public class Cover {

    @JsonProperty("coverageCode")
    private String coverageCode;

    @JsonProperty("coverageName")
    private String coverageName;

    @JsonProperty("risks")
    private List<String> risks;

    @JsonProperty("startDate")
    private ZonedDateTime startDate;

    @JsonProperty("endDate")
    private ZonedDateTime endDate;

    @JsonProperty("sumInsured")
    private BigDecimal sumInsured;

    @JsonProperty("premium")
    private BigDecimal premium;

    @JsonProperty("deductibleId")
    private Long deductibleId;

    @JsonProperty("deductibleText")
    private String deductibleText;

    public Cover() {
    }

    public Cover(String coverageCode, String coverageName, List<String> risks, ZonedDateTime startDate,
                 ZonedDateTime endDate, BigDecimal sumInsured, BigDecimal premium,
                 Long deductibleId, String deductibleText) {
        this.coverageCode = coverageCode;
        this.coverageName = coverageName;
        this.risks = risks;
        this.startDate = startDate;
        this.endDate = endDate;
        this.sumInsured = sumInsured;
        this.premium = premium;
        this.deductibleId = deductibleId;
        this.deductibleText = deductibleText;
    }

    public String getCoverageCode() {
        return coverageCode;
    }

    public void setCoverageCode(String coverageCode) {
        this.coverageCode = coverageCode;
    }

    public String getCoverageName() {
        return coverageName;
    }

    public void setCoverageName(String coverageName) {
        this.coverageName = coverageName;
    }

    public List<String> getRisks() {
        return risks;
    }

    public void setRisks(List<String> risks) {
        this.risks = risks;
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

    public BigDecimal getSumInsured() {
        return sumInsured;
    }

    public void setSumInsured(BigDecimal sumInsured) {
        this.sumInsured = sumInsured;
    }

    public BigDecimal getPremium() {
        return premium;
    }

    public void setPremium(BigDecimal premium) {
        this.premium = premium;
    }

    public Long getDeductibleId() {
        return deductibleId;
    }

    public void setDeductibleId(Long deductibleId) {
        this.deductibleId = deductibleId;
    }

    public String getDeductibleText() {
        return deductibleText;
    }

    public void setDeductibleText(String deductibleText) {
        this.deductibleText = deductibleText;
    }
}
