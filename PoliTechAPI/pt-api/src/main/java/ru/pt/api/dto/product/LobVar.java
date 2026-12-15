package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;
import lombok.AllArgsConstructor;
import lombok.Builder;

/** {@code varCdm} в старых LOB JSON игнорируется при чтении. */
@JsonIgnoreProperties(ignoreUnknown = true)
@Setter
@Getter
@AllArgsConstructor
@Builder
public class LobVar {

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
    private String varValue;

    @JsonProperty("varNr")
    private String varNr;

    @JsonProperty("id")
    private Long id;

    @JsonProperty("parent_id")
    private Long parent_id;

    @JsonProperty("varList")
    private String varList;

    @JsonProperty("isSystem")
    private boolean isSystem;

    @JsonProperty("isDeleted")
    private boolean isDeleted;

    /**
     * Deprecated: дубль {@link #varName}. В API не сериализуется; для старых LOB JSON
     * при чтении игнорируется ({@link JsonIgnoreProperties}).
     */
    @JsonIgnore
    private String name;

    /**
     * Статус в схеме договора ({@code mt_attribute_def.default_state}): ENABLED / DISABLED.
     * При создании LOB атрибуты DISABLED копируются с {@code isDeleted = true}.
     */
    @JsonProperty("defaultState")
    private String defaultState;

    /**
     * Код мастер-документа ({@code mt_attribute_def.master_document_id}); только для OBJECT.
     */
    @JsonProperty("masterDocumentId")
    private String masterDocumentId;

    /**
     * Формат значения: пусто, {@code @код} из {@code ref_formats} или регулярное выражение.
     */
    @JsonProperty("format")
    private String format;

    /** Пример значения для переменной без справочника. */
    @JsonProperty("example")
    private String example;

    // Constructors
    public LobVar() {
    }

    public LobVar(String varCode, String varName, String varPath, String varType, VarDataType varDataType) {
        this.varCode = varCode;
        this.varName = varName;
        this.varPath = varPath;
        this.varType = varType;
        this.varDataType = varDataType;
        this.isDeleted = false;
    }

    public LobVar(String varCode, String varName, String varPath, String varType, String varValue, VarDataType varDataType) {
        this.varCode = varCode;
        this.varName = varName;
        this.varPath = varPath;
        this.varType = varType;
        this.varValue = varValue;
        this.varDataType = varDataType;
        this.isDeleted = false;
    }

    public String getVarValue() {
        if (varValue == null) varValue = "";
        return varValue;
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

    public String getName() {
        return name;
    }
    public void setName(String name) {
        this.name = name;
    }

    public String getDefaultState() {
        return defaultState;
    }

    public void setDefaultState(String defaultState) {
        this.defaultState = defaultState;
    }

    public String getMasterDocumentId() {
        return masterDocumentId;
    }

    public void setMasterDocumentId(String masterDocumentId) {
        this.masterDocumentId = masterDocumentId;
    }
}
