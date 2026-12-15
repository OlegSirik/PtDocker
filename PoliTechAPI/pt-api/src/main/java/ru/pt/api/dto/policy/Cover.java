package ru.pt.api.dto.policy;

import java.math.BigDecimal;
import java.time.ZonedDateTime;
import java.util.List;

public class Cover {

    public static final String RATING_COVER = "RATING_COVER";

    private String coverageCode;
    private String coverageName;
    private List<String> risks;
    private ZonedDateTime startDate;
    private ZonedDateTime endDate;
    private BigDecimal sumInsured;
    private BigDecimal premium;
    private Long deductibleId;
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
