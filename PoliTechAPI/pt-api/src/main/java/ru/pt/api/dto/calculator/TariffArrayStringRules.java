package ru.pt.api.dto.calculator;

import ru.pt.api.dto.exception.BadRequestException;
import ru.pt.api.dto.product.LobCoefficientColumn;
import ru.pt.api.dto.product.LobCoefficientDef;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Колонка {@code ARRAY_STRING} допускает только оператор {@code IN}.
 * Тогда у коэффициента обязательна агрегация результата {@code SUM}, {@code MAX}, {@code MIN} или {@code AVG}.
 * Номера колонок тарифной таблицы должны быть уникальны.
 */
public final class TariffArrayStringRules {

    private TariffArrayStringRules() {
    }

    public static void requireCalculator(List<CoefficientDef> coefficients) {
        if (coefficients == null) {
            return;
        }
        for (CoefficientDef coefficient : coefficients) {
            if (coefficient == null || coefficient.getColumns() == null) {
                continue;
            }
            boolean arrayColumn = false;
            Set<Integer> numbers = new HashSet<>();
            for (CoefficientColumn column : coefficient.getColumns()) {
                if (column == null) {
                    continue;
                }
                requireUniqueNr(coefficient.getVarCode(), column.getNr(), numbers);
                if (!isArrayString(column.getVarDataType())) {
                    continue;
                }
                arrayColumn = true;
                if (!isIn(column.getConditionOperator())) {
                    throw new BadRequestException(
                            "Колонка ARRAY_STRING коэффициента " + coefficient.getVarCode()
                                    + " допускает только оператор IN");
                }
            }
            if (arrayColumn && normalizeAggregate(coefficient.getResultAggregate()) == null) {
                throw new BadRequestException(
                        "Для коэффициента " + coefficient.getVarCode()
                                + " с колонкой ARRAY_STRING нужна агрегация SUM, MAX, MIN или AVG");
            }
        }
    }

    public static void requireLob(List<LobCoefficientDef> coefficients) {
        if (coefficients == null) {
            return;
        }
        for (LobCoefficientDef coefficient : coefficients) {
            if (coefficient == null || coefficient.getColumns() == null) {
                continue;
            }
            boolean arrayColumn = false;
            Set<Integer> numbers = new HashSet<>();
            for (LobCoefficientColumn column : coefficient.getColumns()) {
                if (column == null) {
                    continue;
                }
                requireUniqueNr(coefficient.getVarCode(), column.getNr(), numbers);
                if (!isArrayString(column.getVarDataType())) {
                    continue;
                }
                arrayColumn = true;
                if (!isIn(column.getConditionOperator())) {
                    throw new BadRequestException(
                            "Колонка ARRAY_STRING коэффициента " + coefficient.getVarCode()
                                    + " допускает только оператор IN");
                }
            }
            if (arrayColumn && normalizeAggregate(coefficient.getResultAggregate()) == null) {
                throw new BadRequestException(
                        "Для коэффициента " + coefficient.getVarCode()
                                + " с колонкой ARRAY_STRING нужна агрегация SUM, MAX, MIN или AVG");
            }
        }
    }

    public static boolean isArrayString(String varDataType) {
        return varDataType != null && "ARRAY_STRING".equals(varDataType.trim().toUpperCase(Locale.ROOT));
    }

    public static String normalizeAggregate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String value = raw.trim().toUpperCase(Locale.ROOT);
        return switch (value) {
            case "SUM", "MAX", "MIN", "AVG" -> value.toLowerCase(Locale.ROOT);
            default -> null;
        };
    }

    private static void requireUniqueNr(String coefficientCode, Integer nr, Set<Integer> numbers) {
        if (nr == null) {
            throw new BadRequestException(
                    "Номер колонки коэффициента " + coefficientCode + " обязателен");
        }
        if (!numbers.add(nr)) {
            throw new BadRequestException(
                    "Номера колонок коэффициента " + coefficientCode + " должны быть уникальны");
        }
    }

    private static boolean isIn(String operator) {
        return operator != null && "IN".equals(operator.trim().toUpperCase(Locale.ROOT));
    }
}
