package ru.pt.api.format;

import java.util.UUID;
import java.util.regex.Pattern;

public final class UuidFormatValidator implements BuiltinFormatValidator {

    private static final Pattern UUID_TEXT = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

    @Override
    public String code() {
        return "uuid";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null || !UUID_TEXT.matcher(value.trim()).matches()) {
            return false;
        }
        try {
            UUID.fromString(value.trim());
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
