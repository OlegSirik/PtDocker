package ru.pt.api.format;

public final class BooleanFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "boolean";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        return "true".equalsIgnoreCase(text) || "false".equalsIgnoreCase(text);
    }
}
