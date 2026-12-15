package ru.pt.rules.service;

import org.springframework.stereotype.Component;
import ru.pt.domain.model.PvVarDefinition;
import ru.pt.domain.model.VariableContext;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Тот же набор переменных, что уходит в CEL-валидацию договора.
 */
@Component
public class CelVariableMapper {

    public Map<String, Object> toVariables(VariableContext varCtx) {
        Map<String, Object> variables = new HashMap<>();
        if (varCtx == null) {
            return variables;
        }
        for (PvVarDefinition def : varCtx.getDefinitions()) {
            String code = def.getCode();
            variables.put(code, toCelActivationValue(varCtx, def));
        }
        varCtx.getValues().forEach((k, v) -> variables.putIfAbsent(k, decodeCelValue(v)));
        return variables;
    }

    private Object toCelActivationValue(VariableContext varCtx, PvVarDefinition def) {
        String code = def.getCode();
        BigDecimal numeric = varCtx.getDecimal(code);
        if (numeric != null) {
            return numeric.stripTrailingZeros().toPlainString();
        }
        Object raw = varCtx.get(code);
        if (raw == null) {
            if (isNumericPolicyVar(code, def)) {
                return "0";
            }
            return null;
        }
        if (raw instanceof String s) {
            if (s.trim().isEmpty() && isNumericPolicyVar(code, def)) {
                return "0";
            }
            return s;
        }
        if (raw instanceof Number) {
            BigDecimal asDecimal = varCtx.getDecimal(code);
            return asDecimal != null ? asDecimal.stripTrailingZeros().toPlainString() : raw.toString();
        }
        return raw;
    }

    private static Object decodeCelValue(Object value) {
        if (value instanceof BigDecimal bd) {
            return bd.stripTrailingZeros().toPlainString();
        }
        return value;
    }

    private static boolean isNumericPolicyVar(String code, PvVarDefinition def) {
        if (def.getType() == PvVarDefinition.Type.NUMBER) {
            return true;
        }
        String lower = code.toLowerCase();
        return lower.contains("premium") || lower.contains("suminsured") || lower.endsWith("_amount");
    }
}
