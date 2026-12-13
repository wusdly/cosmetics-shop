package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.util.StringUtils;

import java.util.Locale;

final class CatalogFields {
    private CatalogFields() {
    }

    static String requiredText(String value, String field) {
        if (StringUtils.isNullOrBlank(value)) {
            throw new ValidationException(field + ": укажите значение.");
        }
        return value.strip();
    }

    static String identifier(String value, String field) {
        String normalized = requiredText(value, field).toUpperCase(Locale.ROOT);
        if (normalized.codePoints().anyMatch(Character::isWhitespace)) {
            throw new ValidationException(field + ": используйте одно слово.");
        }
        return normalized;
    }
}
