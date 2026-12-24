package ru.pt.api.format;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Единая проверка формата переменной.
 * Пустой формат, null и пустая строка — значение подходит.
 * Формат с префиксом {@code @} — встроенный код ({@code @email}, {@code @date}).
 * Иначе строка — регулярное выражение на всё значение.
 */
public final class VarFormatValidator {

    private static final Map<String, BuiltinFormatValidator> BUILTIN = new LinkedHashMap<>();

    static {
        List<BuiltinFormatValidator> validators = List.of(
                new EmailFormatValidator(),
                new PhoneFormatValidator(),
                new PhoneRuFormatValidator(),
                new DateFormatValidator(),
                new DateTimeFormatValidator(),
                new DurationFormatValidator(),
                new SnilsFormatValidator(),
                new InnFFormatValidator(),
                new InnUFormatValidator(),
                new UuidFormatValidator(),
                new UrlFormatValidator(),
                new OgrnFormatValidator(),
                new KppFormatValidator(),
                new BikFormatValidator(),
                new BooleanFormatValidator()
        );
        for (BuiltinFormatValidator validator : validators) {
            BUILTIN.put(validator.code(), validator);
        }
    }

    private VarFormatValidator() {
    }

    public static boolean isValid(String format, String value) {
        if (format == null || format.isBlank()) {
            return true;
        }
        if (isEmpty(value)) {
            return true;
        }
        String spec = format.trim();
        if (spec.startsWith("@")) {
            String code = spec.substring(1).trim().toLowerCase(Locale.ROOT);
            BuiltinFormatValidator validator = BUILTIN.get(code);
            if (validator == null) {
                return true;
            }
            try {
                return validator.isValid(value.trim());
            } catch (RuntimeException ex) {
                return false;
            }
        }
        try {
            return Pattern.compile(spec).matcher(value.trim()).matches();
        } catch (RuntimeException ex) {
            return false;
        }
    }

    /** null, пустая строка и текст {@code null} формат не проверяются. */
    public static boolean isEmpty(String value) {
        if (value == null) {
            return true;
        }
        String text = value.trim();
        return text.isEmpty() || "null".equalsIgnoreCase(text);
    }
}
