package ru.pt.api.dto.policyv3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

//@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonInclude(JsonInclude.Include.NON_EMPTY) 
@JsonIgnoreProperties(ignoreUnknown = true)
public class InsuredObject {

    @JsonProperty("packageCode")
    private String  packageCode;  // Тип число ???????

    @JsonProperty("coverages")
    private List<Cover> coverages;

    @JsonProperty("objectId")
    private String objectId;

    @JsonProperty("sumInsured")
    private BigDecimal sumInsured;

    @JsonProperty("premium")
    private BigDecimal premium;

    @JsonProperty("deductibleId")
    private Long deductibleId;

    @JsonProperty("deductibleText")
    private String deductibleText;

    // Additional attributes
    private Map<String, Object> additionalAttributes;

    private String ioType;
    // Constructors
    public InsuredObject() {}

    public InsuredObject(BigDecimal sumInsured, String packageCode, List<Cover> coverages, String objectId) {
        
        this.sumInsured = sumInsured;
        this.packageCode = packageCode;
        this.coverages = coverages;
        this.objectId = objectId;
    }

    // Getters and Setters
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

    public String getPackageCode() {
        return packageCode;
    }

    public void setPackageCode(String packageCode) {
        this.packageCode = packageCode;
    }

    public List<Cover> getCoverages() {
        if (coverages == null) {
            coverages = new ArrayList<Cover>();
        }
        return coverages;
    }

    public void setCoverages(List<Cover> coverages) {
        this.coverages = coverages;
    }

    public String getObjectId() {
        return objectId;
    }

    public void setObjectId(String objectId) {
        this.objectId = objectId;
    }

    @JsonIgnore
    public Map<String, Object> getAdditionalAttributes() {
        return additionalAttributes;
    }

    public void setAdditionalAttributes(Map<String, Object> additionalAttributes) {
        this.additionalAttributes = additionalAttributes;
    }

    // Capture unknown properties during deserialization
    @JsonAnySetter
    public void setAdditionalAttribute(String key, Object value) {
        if (additionalAttributes == null) {
            additionalAttributes = new HashMap<>();
        }
        additionalAttributes.put(key, value);
    }

    // Serialize additional attributes back to JSON as top-level properties
    @JsonAnyGetter
    public Map<String, Object> getAdditionalAttributesForJson() {
        return AdditionalAttributesJson.forJson(additionalAttributes);
    }

    public String getIoType() {
        return ioType;
    }

    public void setIoType(String ioType) {
        this.ioType = ioType;
    }
}
