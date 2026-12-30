package ru.pt.api.dto.calculator;

import ru.pt.api.dto.product.VarDataType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Синхронизация vars из coefficients и проверка ссылок формул/колонок.
 * POLICY и COVER пересобираются сервисом калькулятора до этого шага.
 * Ошибки пишутся в {@link CalculatorModel#getErrors()}, сохранение не блокируется.
 */
public final class CalculatorIntegrity {

    private CalculatorIntegrity() {
    }

    public static void normalizeAndValidate(CalculatorModel model) {
        if (model == null) {
            return;
        }

        // Перед проверками сбрасываем ошибки прошлого сохранения / из запроса.
        model.setErrors(new ArrayList<>());
        List<CalculatorError> errors = model.getErrors();

        List<CalculatorVar> vars = model.getVars() != null ? new ArrayList<>(model.getVars()) : new ArrayList<>();
        vars.removeIf(CalculatorIntegrity::isCoefficientVar);

        Set<String> existingCodes = new HashSet<>();
        for (CalculatorVar var : vars) {
            if (var != null && var.getVarCode() != null && !var.getVarCode().isBlank()) {
                existingCodes.add(var.getVarCode().trim());
            }
        }

        if (model.getCoefficients() != null) {
            for (CoefficientDef coefficient : model.getCoefficients()) {
                if (coefficient == null || coefficient.getVarCode() == null || coefficient.getVarCode().isBlank()) {
                    continue;
                }
                String code = coefficient.getVarCode().trim();
                if (existingCodes.contains(code)) {
                    continue;
                }
                String name = coefficient.getVarName() != null && !coefficient.getVarName().isBlank()
                        ? coefficient.getVarName()
                        : code;
                CalculatorVar coefficientVar = new CalculatorVar(code, name, CalcVarKind.COEFFICIENT, VarDataType.NUMBER);
                vars.add(coefficientVar);
                existingCodes.add(code);
            }
        }

        model.setVars(vars);

        Set<String> varCodes = new HashSet<>();
        for (CalculatorVar var : vars) {
            if (var != null && var.getVarCode() != null && !var.getVarCode().isBlank()) {
                varCodes.add(var.getVarCode().trim());
            }
        }

        if (model.getFormulas() != null) {
            for (FormulaDef formula : model.getFormulas()) {
                if (formula == null || formula.getLines() == null) {
                    continue;
                }
                for (FormulaLine line : formula.getLines()) {
                    if (line == null) {
                        continue;
                    }
                    requireVarOrBlank(varCodes, line.getConditionLeft(), errors, true);
                    requireVarOrBlank(varCodes, line.getConditionRight(), errors, true);
                    requireVarOrBlank(varCodes, line.getExpressionResult(), errors, true);
                    requireVarOrBlank(varCodes, line.getExpressionLeft(), errors, true);
                    requireVarOrBlank(varCodes, line.getExpressionRight(), errors, true);
                }
            }
        }

        if (model.getCoefficients() != null) {
            for (CoefficientDef coefficient : model.getCoefficients()) {
                if (coefficient == null || coefficient.getColumns() == null) {
                    continue;
                }
                boolean arrayColumn = false;
                Set<Integer> columnNumbers = new HashSet<>();
                for (CoefficientColumn column : coefficient.getColumns()) {
                    if (column == null) {
                        continue;
                    }
                    requireVarOrBlank(varCodes, column.getVarCode(), errors, false);
                    if (column.getNr() == null || !columnNumbers.add(column.getNr())) {
                        errors.add(new CalculatorError(
                                "номера колонок коэффициента " + coefficient.getVarCode()
                                        + " должны быть уникальны"));
                    }
                    if (TariffArrayStringRules.isArrayString(column.getVarDataType())) {
                        arrayColumn = true;
                        if (column.getConditionOperator() == null
                                || !"IN".equals(column.getConditionOperator().trim().toUpperCase())) {
                            errors.add(new CalculatorError(
                                    "колонка ARRAY_STRING коэффициента " + coefficient.getVarCode()
                                            + " допускает только оператор IN"));
                        }
                    }
                }
                if (arrayColumn && TariffArrayStringRules.normalizeAggregate(coefficient.getResultAggregate()) == null) {
                    errors.add(new CalculatorError(
                            "для коэффициента " + coefficient.getVarCode()
                                    + " с колонкой ARRAY_STRING нужна агрегация SUM, MAX, MIN или AVG"));
                }
            }
        }
    }

    private static boolean isCoefficientVar(CalculatorVar var) {
        if (var == null) {
            return false;
        }
        if (var.getVarKind() == CalcVarKind.COEFFICIENT) {
            return true;
        }
        return CalcVarKind.parse(var.getVarType()) == CalcVarKind.COEFFICIENT;
    }

    private static void requireVarOrBlank(
            Set<String> varCodes,
            String code,
            List<CalculatorError> errors,
            boolean formulaRef) {
        if (code == null || code.isBlank()) {
            if (!formulaRef) {
                errors.add(new CalculatorError("коэффициент ссылается на не известную переменную "));
            }
            return;
        }
        String trimmed = code.trim();
        if (varCodes.contains(trimmed)) {
            return;
        }
        if (formulaRef) {
            errors.add(new CalculatorError("калькулятор ссылается на не известную переменную " + trimmed));
        } else {
            errors.add(new CalculatorError("коэффициент ссылается на не известную переменную " + trimmed));
        }
    }
}
