package ru.pt.api.format;

public final class PhoneFormatValidator implements BuiltinFormatValidator {

    private static final int MAX_DIGITS = 15;

    @Override
    public String code() {
        return "phone";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.length() < 2 || text.charAt(0) != '+') {
            return false;
        }
        String digits = text.substring(1);
        if (digits.isEmpty() || digits.length() > MAX_DIGITS) {
            return false;
        }
        for (int i = 0; i < digits.length(); i++) {
            char ch = digits.charAt(i);
            if (ch < '0' || ch > '9') {
                return false;
            }
        }
        return true;
    }
}