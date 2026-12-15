package ru.pt.api.format;

public final class PhoneRuFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "phone_ru";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String digits = value.replaceAll("\\D", "");
        if (digits.length() != 11) {
            return false;
        }
        char first = digits.charAt(0);
        // +7… / 8… — оба допустимы для российского номера
        return first == '7' || first == '8';
    }
}
