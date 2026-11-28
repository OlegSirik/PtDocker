package ru.pt.api.dto.policy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class InsuredObject {

    private String packageCode;
    private List<Cover> coverages;
    private String objectId;
    private BigDecimal sumInsured;
    private Map<String, Object> additionalAttributes;
    private String ioType;

    public InsuredObject() {
    }

    public InsuredObject(BigDecimal sumInsured, String packageCode, List<Cover> coverages, String objectId) {
        this.sumInsured = sumInsured;
        this.packageCode = packageCode;
        this.coverages = coverages;
        this.objectId = objectId;
    }

    public BigDecimal getSumInsured() {
        return sumInsured;
    }

    public void setSumInsured(BigDecimal sumInsured) {
        this.sumInsured = sumInsured;
    }

    public String getPackageCode() {
        return packageCode;
    }

    public void setPackageCode(String packageCode) {
        this.packageCode = packageCode;
    }

    public List<Cover> getCoverages() {
        if (coverages == null) {
            coverages = new ArrayList<>();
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

    public Map<String, Object> getAdditionalAttributes() {
        return additionalAttributes;
    }

    public void setAdditionalAttributes(Map<String, Object> additionalAttributes) {
        this.additionalAttributes = additionalAttributes;
    }

    public void setAdditionalAttribute(String key, Object value) {
        if (additionalAttributes == null) {
            additionalAttributes = new HashMap<>();
        }
        additionalAttributes.put(key, value);
    }

    public String getIoType() {
        return ioType;
    }

    public void setIoType(String ioType) {
        this.ioType = ioType;
    }
}
