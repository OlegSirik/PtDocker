package ru.pt.api.format;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;

public final class DateTimeFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "date-time";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        String text = value.trim();
        if (text.isEmpty()) {
            return false;
        }
        try {
            TemporalAccessor parsed = DateTimeFormatter.ISO_DATE_TIME.parse(text);
            return parsed.isSupported(ChronoField.YEAR)
                    && parsed.isSupported(ChronoField.MONTH_OF_YEAR)
                    && parsed.isSupported(ChronoField.DAY_OF_MONTH)
                    && parsed.isSupported(ChronoField.HOUR_OF_DAY)
                    && parsed.isSupported(ChronoField.MINUTE_OF_HOUR)
                    && parsed.isSupported(ChronoField.SECOND_OF_MINUTE);
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}
