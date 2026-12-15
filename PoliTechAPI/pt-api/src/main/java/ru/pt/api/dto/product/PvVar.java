package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonProperty;


public class PvVar {

    @JsonProperty("varDataType")
    private VarDataType varDataType;

    @JsonProperty("varCode")
    private String varCode;

    @JsonProperty("varName")
    private String varName;

    @JsonProperty("varPath")
    private String varPath;

    @JsonProperty("varType")
    private String varType;

    @JsonProperty("varValue")
    private String varValue = "";

    @JsonProperty("varCdm")
    private String varCdm;

    @JsonProperty("varNr")
    private String varNr;

    @JsonProperty("id")
    private Long id;

    @JsonProperty("parent_id")
    private Long parent_id;

    @JsonProperty("varList")
    private String varList;

    @JsonProperty("format")
    private String format;

    @JsonProperty("example")
    private String example;

    @JsonProperty("isSystem")
    private boolean isSystem;

    @JsonProperty("isDeleted")
    private boolean isDeleted = false;
    
    @JsonProperty("isTarifFactor")
    private boolean isTarifFactor = false;
    
    @JsonProperty("isOptional")
    private boolean isOptional = true;

    @JsonProperty("name")
    private String name;
    
    // Constructors
    public PvVar() {}

    public PvVar(String varCode, String varName, String varPath, String varType, VarDataType varDataType) {
        this.varCode = varCode;
        this.varName = varName;
        this.varPath = varPath;
        this.varType = varType;
        this.varDataType = varDataType;
    }
    public PvVar(String varCode, String varName, String varPath, String varType, String varValue, VarDataType varDataType) {
        this.varCode = varCode;
        this.varName = varName;
        this.varPath = varPath;
        this.varType = varType;
        this.varValue = varValue;
        this.varDataType = varDataType;
    }

    public PvVar(String varCode, String varName, String varPath, String varType, String varValue, VarDataType varDataType, String varCdm, String varNr) {
        this.varCode = varCode;
        this.varName = varName;
        this.varPath = varPath;
        this.varType = varType;
        this.varValue = varValue;
        this.varDataType = varDataType;
        this.varCdm = varCdm;
        this.varNr = varNr;
    }

    public PvVar(LobVar lobVar) {
        this.varCode = lobVar.getVarCode();
        this.varName = lobVar.getVarName();
        this.varPath = lobVar.getVarPath();
        this.varType = lobVar.getVarType();
        this.varValue = lobVar.getVarValue();
        this.varDataType = lobVar.getVarDataType();
        this.varNr = lobVar.getVarNr();
        this.id = lobVar.getId();
        this.parent_id = lobVar.getParent_id();
        this.varList = lobVar.getVarList() != null ? lobVar.getVarList() : "";
        this.format = lobVar.getFormat();
        this.example = lobVar.getExample();
        this.isSystem = lobVar.getIsSystem();
        this.isDeleted = lobVar.getIsDeleted();
        this.name = lobVar.getName();
    }
    // Getters and Setters
    public String getVarCode() {
        return varCode;
    }

    public void setVarCode(String varCode) {
        this.varCode = varCode;
    }

    public String getVarName() {
        return varName;
    }

    public void setVarName(String varName) {
        this.varName = varName;
    }

    public String getVarPath() {
        return varPath;
    }

    public void setVarPath(String varPath) {
        this.varPath = varPath;
    }

    public String getVarType() {
        return varType;
    }

    public void setVarType(String varType) {
        this.varType = varType;
    }

    public String getVarValue() {
        if (varValue == null) varValue = "";
        return varValue;
    }

    public void setVarValue(String varValue) {
        this.varValue = varValue;
    }

    public VarDataType getVarDataType() {
        return varDataType;
    }

    public void setVarDataType(VarDataType varDataType) {
        this.varDataType = varDataType;
    }

    public String getVarCdm() {
        return varCdm;
    }

    public void setVarCdm(String varCdm) {
        this.varCdm = varCdm;
    }

    public String getVarNr() {
        return varNr;
    }

    public void setVarNr(String varNr) {
        this.varNr = varNr;
    }

    public Long getId() {
        return id;
    }
    public void setId(Long id) {
        this.id = id;
    }

    public Long getParent_id() {
        return parent_id;
    }
    public void setParent_id(Long parent_id) {
        this.parent_id = parent_id;
    }

    public String getVarList() {
        return varList;
    }

    public void setVarList(String varList) {
        this.varList = varList;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public String getExample() {
        return example;
    }

    public void setExample(String example) {
        this.example = example;
    }

    public boolean getIsSystem() {
        return isSystem;
    }
    public void setIsSystem(boolean isSystem) {
        this.isSystem = isSystem;
    }

    public boolean getIsDeleted() {
        return this.isDeleted;
    }
    public void setIsDeleted(boolean isDeleted) {
        this.isDeleted = isDeleted;
    }

    public boolean getIsTarifFactor() {
        return isTarifFactor;
    }
    public void setIsTarifFactor(boolean isTarifFactor) {
        this.isTarifFactor = isTarifFactor;
    }

    public boolean getIsOptional() {
        return isOptional;
    }
    public void setIsOptional(boolean isOptional) {
        this.isOptional = isOptional;
    }

    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }
    public static PvVar varSumInsured(String coverCode) {
        return new PvVar("co_" + coverCode + "_sumInsured"
        , "Страховая сумма по  " + coverCode
        , "insuredObjects[0].coverages[?(@.coverageCode == \"" + coverCode + "\")].sumInsured"
        , "IN"
        , ""
        , VarDataType.NUMBER
        , "coverage.co_" + coverCode + "_sumInsured"
        , "1001");
    }
    public static PvVar varPremium(String coverCode) {
        return new PvVar("co_" + coverCode + "_premium"
        , "Премия по  " + coverCode
        , "insuredObjects[0].coverages[?(@.coverageCode == \"" + coverCode + "\")].premium"
        , "IN", "", VarDataType.NUMBER, "coverage.co_" + coverCode + "_premium", "1001");
    }
    public static PvVar varDeductibleNr(String coverCode) {
        return new PvVar("co_" + coverCode + "_deductibleNr"
        , "Id франшизы по  " + coverCode
        , "insuredObjects[0].coverages[?(@.coverageCode == \"" + coverCode + "\")].deductibleId"
        , "IN", "", VarDataType.NUMBER, "coverage.co_" + coverCode + "_deductibleNr", "1001");
    }
/* 
    public static PvVar varLimitMin(String coverCode) {
        return new PvVar("co_" + coverCode + "_limitMin"
        , "Лимит ответственности (min) по  " + coverCode
        , "insuredObjects[0].coverages[?(@.coverageCode == \"" + coverCode + "\")].limitMin"
        , "VAR", "", VarDataType.NUMBER, "coverage.co_" + coverCode + "_limitMin", "1001");
    }
    public static PvVar varLimitMax(String coverCode) {
        return new PvVar("co_" + coverCode + "_limitMax"
        , "Лимит ответственности (max) по  " + coverCode
        , "insuredObjects[0].coverages[?(@.coverageCode == \"" + coverCode + "\")].limitMax"
        , "VAR", "", VarDataType.NUMBER, "coverage.co_" + coverCode + "_limitMax", "1001");
    }
*/
}
