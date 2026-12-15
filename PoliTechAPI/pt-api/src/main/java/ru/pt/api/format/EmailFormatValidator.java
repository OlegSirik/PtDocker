package ru.pt.api.format;

import java.util.regex.Pattern;

public final class EmailFormatValidator implements BuiltinFormatValidator {

    private static final int MAX_LENGTH = 254;
    private static final Pattern EMAIL = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$");

    @Override
    public String code() {
        return "email";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.isEmpty() || text.length() > MAX_LENGTH) {
            return false;
        }
        int at = text.indexOf('@');
        if (at <= 0 || at != text.lastIndexOf('@') || at == text.length() - 1) {
            return false;
        }
        String local = text.substring(0, at);
        String domain = text.substring(at + 1);
        if (local.isEmpty()
                || local.startsWith(".")
                || local.endsWith(".")
                || local.contains("..")
                || domain.contains("..")) {
            return false;
        }
        return EMAIL.matcher(text).matches();
    }
}
