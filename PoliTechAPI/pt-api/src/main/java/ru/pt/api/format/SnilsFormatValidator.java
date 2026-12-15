package ru.pt.api.format;

import java.util.regex.Pattern;

public final class SnilsFormatValidator implements BuiltinFormatValidator {

    private static final Pattern SNILS = Pattern.compile("^\\d{3}-\\d{3}-\\d{3} \\d{2}$");

    @Override
    public String code() {
        return "snils";
    }

    @Override
    public boolean isValid(String value) {
        return value != null && SNILS.matcher(value.trim()).matches();
    }
}
