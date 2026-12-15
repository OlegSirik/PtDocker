package ru.pt.api.dto.policyv3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Сериализация {@code additionalAttributes}: пустые map/list не попадают в JSON.
 */
final class AdditionalAttributesJson {

    private AdditionalAttributesJson() {
    }

    static Map<String, Object> forJson(Map<String, Object> attrs) {
        if (attrs == null || attrs.isEmpty()) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : attrs.entrySet()) {
            Object pruned = prune(entry.getValue());
            if (pruned != null) {
                out.put(entry.getKey(), pruned);
            }
        }
        return out.isEmpty() ? null : out;
    }

    @SuppressWarnings("unchecked")
    private static Object prune(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> nested = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (entry.getKey() == null) {
                    continue;
                }
                Object pruned = prune(entry.getValue());
                if (pruned != null) {
                    nested.put(String.valueOf(entry.getKey()), pruned);
                }
            }
            return nested.isEmpty() ? null : nested;
        }
        if (value instanceof List<?> list) {
            List<Object> nested = new ArrayList<>();
            for (Object item : list) {
                Object pruned = prune(item);
                if (pruned != null) {
                    nested.add(pruned);
                }
            }
            return nested.isEmpty() ? null : nested;
        }
        if (value instanceof String s && s.isBlank()) {
            return null;
        }
        return value;
    }
}
