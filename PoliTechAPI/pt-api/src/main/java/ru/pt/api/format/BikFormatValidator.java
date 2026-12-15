package ru.pt.api.format;

public final class BikFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "bik";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null || value.length() != 9) {
            return false;
        }
        for (char c : value.toCharArray()) {
            if (!Character.isDigit(c)) {
                return false;
            }
        }
        return true;
    }
}
