package ru.vsu.cosmeticsshop.util;

public final class StringUtils {
    private StringUtils() {
    }

    public static boolean isNullOrBlank(String value) {
        return value == null || value.isBlank();
    }
}
