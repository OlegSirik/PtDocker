package ru.pt.api.format;

public final class KppFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "kpp";
    }

    @Override
    public boolean isValid(String value) {
        return digits(value, 9);
    }

    private static boolean digits(String value, int length) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.length() != length) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch < '0' || ch > '9') {
                return false;
            }
        }
        return true;
    }
}
