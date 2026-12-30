package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Запрос на создание/обновление расширяемого атрибута в {@code mpVars} LOB
 * ({@code policy.attributes.*} / {@code insuredObjects[0].attributes.*}).
 * В {@code mt_attribute_def} не пишется.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class LobExtensionAttributeRequest {

    /**
     * Родитель: {@code POLICY} ({@code pl_attr}) или {@code INSOBJECT} ({@code io_attr}).
     */
    @JsonProperty("parent")
    private String parent;

    /**
     * Код параметра в JSON (camelCase): латиница и цифры, первый символ lowercase.
     * В схеме сохраняется как {@code pl_attr_}{@code code} или {@code io_attr_}{@code code}.
     */
    @JsonProperty("code")
    private String code;

    /** {@code STRING}, {@code NUMBER} или {@code ARRAY_STRING}. */
    @JsonProperty("varDataType")
    private VarDataType varDataType;

    @JsonProperty("varName")
    private String varName;

    @JsonProperty("varList")
    private String varList;

    @JsonProperty("format")
    private String format;

    @JsonProperty("example")
    private String example;

    public String getParent() {
        return parent;
    }

    public void setParent(String parent) {
        this.parent = parent;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public VarDataType getVarDataType() {
        return varDataType;
    }

    public void setVarDataType(VarDataType varDataType) {
        this.varDataType = varDataType;
    }

    public String getVarName() {
        return varName;
    }

    public void setVarName(String varName) {
        this.varName = varName;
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
}
