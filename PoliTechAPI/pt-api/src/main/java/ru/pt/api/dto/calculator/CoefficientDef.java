package ru.pt.api.dto.calculator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class CoefficientDef {
    private String varCode;
    private String varName;
    private String altVarCode;
    private BigDecimal altVarValue;
    private String errorTextIfNotFound;
    /** {@code SUM}, {@code MAX}, {@code MIN} или {@code AVG}. Обязателен, если есть колонка {@code ARRAY_STRING}. */
    private String resultAggregate;

    private List<CoefficientColumn> columns = new ArrayList<>();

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

    public List<CoefficientColumn> getColumns() {
        return columns;
    }

    public void setColumns(List<CoefficientColumn> columns) {
        this.columns = columns;
    }

    public void setAltVarCode(String altVarCode) {
        this.altVarCode = altVarCode;
    }

    public String getAltVarCode() {
        return altVarCode;
    }

    public void setAltVarValue(BigDecimal value) {
        this.altVarValue = value;
    }

    public BigDecimal getAltVarValue() {
        return this.altVarValue;
    }

    public String getErrorTextIfNotFound() {
        return errorTextIfNotFound;
    }

    public void setErrorTextIfNotFound(String errorTextIfNotFound) {
        this.errorTextIfNotFound = errorTextIfNotFound;
    }

    public String getResultAggregate() {
        return resultAggregate;
    }

    public void setResultAggregate(String resultAggregate) {
        this.resultAggregate = resultAggregate;
    }
}