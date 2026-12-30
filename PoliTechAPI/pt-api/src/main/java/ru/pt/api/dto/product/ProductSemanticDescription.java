package ru.pt.api.dto.product;

import java.util.List;

public class ProductSemanticDescription {

    private String summary;

    private String insuredObject;

    private List<String> coverages;

    private List<String> features;
    
    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getInsuredObject() {
        return insuredObject;
    }

    public void setInsuredObject(String insuredObject) {
        this.insuredObject = insuredObject;
    }

    public List<String> getCoverages() {
        return coverages;
    }

    public void setCoverages(List<String> coverages) {
        this.coverages = coverages;
    }

    public List<String> getFeatures() {
        return features;
    }

    public void setFeatures(List<String> features) {
        this.features = features;
    }
}
