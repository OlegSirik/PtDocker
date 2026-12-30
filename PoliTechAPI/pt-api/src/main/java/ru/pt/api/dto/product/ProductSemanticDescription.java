package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

/**
 * Semantic profile of a product version used for similarity search.
 * This is internal product classification, not marketing copy.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductSemanticDescription {

    @JsonProperty("summary")
    private String summary;

    @JsonProperty("insuredObject")
    private String insuredObject;

    @JsonProperty("policyholder")
    private String policyholder;

    @JsonProperty("coverages")
    private List<String> coverages = new ArrayList<>();

    @JsonProperty("exclusions")
    private List<String> exclusions = new ArrayList<>();

    @JsonProperty("tariffFactors")
    private List<String> tariffFactors = new ArrayList<>();

    @JsonProperty("calculationModel")
    private String calculationModel;

    @JsonProperty("features")
    private List<String> features = new ArrayList<>();

    /** Flattened text prepared for lexical / vector similarity search. */
    @JsonProperty("searchText")
    private String searchText;

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public String getInsuredObject() { return insuredObject; }
    public void setInsuredObject(String insuredObject) { this.insuredObject = insuredObject; }

    public String getPolicyholder() { return policyholder; }
    public void setPolicyholder(String policyholder) { this.policyholder = policyholder; }

    public List<String> getCoverages() { return coverages; }
    public void setCoverages(List<String> coverages) { this.coverages = coverages; }

    public List<String> getExclusions() { return exclusions; }
    public void setExclusions(List<String> exclusions) { this.exclusions = exclusions; }

    public List<String> getTariffFactors() { return tariffFactors; }
    public void setTariffFactors(List<String> tariffFactors) { this.tariffFactors = tariffFactors; }

    public String getCalculationModel() { return calculationModel; }
    public void setCalculationModel(String calculationModel) { this.calculationModel = calculationModel; }

    public List<String> getFeatures() { return features; }
    public void setFeatures(List<String> features) { this.features = features; }

    public String getSearchText() { return searchText; }
    public void setSearchText(String searchText) { this.searchText = searchText; }
}
