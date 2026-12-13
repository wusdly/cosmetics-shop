package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.exception.ValidationException;

import java.math.BigDecimal;
import java.util.regex.Pattern;

final class CommandArguments {
    private static final Pattern DECIMAL_PRICE = Pattern.compile("-?[0-9]+(?:\\.[0-9]+)?");

    private CommandArguments() {
    }

    static int integer(String value, String fieldName) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new ValidationException(fieldName + ": укажите целое число в допустимом диапазоне.");
        }
    }

    static BigDecimal price(String value) {
        if (!DECIMAL_PRICE.matcher(value).matches()) {
            throw new ValidationException("Введите цену числом, например 790.00.");
        }
        return new BigDecimal(value);
    }
}
