package ru.pt.api.format;

import java.time.Duration;
import java.time.Period;
import java.time.format.DateTimeParseException;

public final class DurationFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "duration";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.length() < 2 || text.charAt(0) != 'P') {
            return false;
        }
        try {
            int timeAt = text.indexOf('T');
            if (timeAt < 0) {
                Period.parse(text);
                return true;
            }
            if (timeAt != text.lastIndexOf('T') || timeAt == text.length() - 1 || text.indexOf('W') >= 0) {
                return false;
            }
            String datePart = text.substring(0, timeAt);
            if (datePart.length() > 1) {
                Period.parse(datePart);
            }
            Duration.parse("P" + text.substring(timeAt));
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
