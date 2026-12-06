package ru.pt.api.dto.product;

import com.fasterxml.jackson.annotation.JsonInclude;
import ru.pt.api.dto.calculator.CalculatorModel;
import ru.pt.api.dto.calculator.CoefficientDataRow;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Калькулятор одного пакета и строки его тарифных таблиц.
 * Ключ {@code tables} — {@code varCode} коэффициента.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProductBundleCalculator {

    private CalculatorModel calculator;
    private Map<String, List<CoefficientDataRow>> tables = new LinkedHashMap<>();

    public CalculatorModel getCalculator() {
        return calculator;
    }

    public void setCalculator(CalculatorModel calculator) {
        this.calculator = calculator;
    }

    public Map<String, List<CoefficientDataRow>> getTables() {
        return tables;
    }

    public void setTables(Map<String, List<CoefficientDataRow>> tables) {
        this.tables = tables != null ? tables : new LinkedHashMap<>();
    }
}
