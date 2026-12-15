package ru.pt.api.format;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

public final class DateFormatValidator implements BuiltinFormatValidator {

    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    @Override
    public String code() {
        return "date";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        String datePart = text;
        if (text.length() > 10 && (text.charAt(10) == 'T' || text.charAt(10) == ' ')) {
            datePart = text.substring(0, 10);
        }
        if (datePart.length() != 10) {
            return false;
        }
        try {
            LocalDate.parse(datePart, ISO_DATE);
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
