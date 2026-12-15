package ru.pt.api.format;

/**
 * Проверка значения по одному коду из {@code ref_formats}.
 * Пока алгоритм не задан, реализация возвращает {@code true}.
 */
public interface BuiltinFormatValidator {

    String code();

    boolean isValid(String value);
}
