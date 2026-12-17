package ru.vsu.cosmeticsshop.web;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class Json {
    private static final String STRING = "\"(?:[^\"\\\\\\x00-\\x1f]|\\\\(?:[\"\\\\/bfnrt]|u[0-9a-fA-F]{4}))*+\"";
    private static final String NUMBER = "-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?";
    private static final Pattern FIELD = Pattern.compile("(" + STRING + ")[ \\t\\r\\n]*:[ \\t\\r\\n]*("
            + STRING + "|" + NUMBER + ")");
    private static final Pattern WHITESPACE = Pattern.compile("^[ \\t\\r\\n]+|[ \\t\\r\\n]+$");
    private static final Pattern ESCAPE = Pattern.compile("\\\\(u[0-9a-fA-F]{4}|.)");

    static Map<String, Object> read(String input) {
        Map<String, Object> fields = new LinkedHashMap<>();
        String remaining = trimWhitespace(input);
        if (!remaining.startsWith("{") || !remaining.endsWith("}")) {
            throw invalid();
        }
        remaining = trimWhitespace(remaining.substring(1, remaining.length() - 1));
        if (remaining.isEmpty()) {
            return fields;
        }
        while (!remaining.isEmpty()) {
            Matcher field = FIELD.matcher(remaining);
            if (!field.lookingAt()) {
                throw invalid();
            }
            String key = unquote(field.group(1));
            String value = field.group(2);
            Object parsed = value.startsWith("\"") ? unquote(value) : new BigDecimal(value);
            if (fields.putIfAbsent(key, parsed) != null) {
                throw invalid();
            }
            remaining = trimWhitespace(remaining.substring(field.end()));
            if (remaining.isEmpty()) {
                return fields;
            }
            if (!remaining.startsWith(",")) {
                throw invalid();
            }
            remaining = trimWhitespace(remaining.substring(1));
        }
        throw invalid();
    }

    private static String trimWhitespace(String input) {
        return WHITESPACE.matcher(input).replaceAll("");
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Ожидается JSON-объект со строками и числами.");
    }

    private static String unquote(String token) {
        String result = ESCAPE.matcher(token.substring(1, token.length() - 1)).replaceAll(match -> {
            String escape = match.group(1);
            String character = switch (escape.charAt(0)) {
                case 'u' -> String.valueOf((char) Integer.parseInt(escape.substring(1), 16));
                case 'b' -> "\b";
                case 'f' -> "\f";
                case 'n' -> "\n";
                case 'r' -> "\r";
                case 't' -> "\t";
                default -> escape;
            };
            return Matcher.quoteReplacement(character);
        });
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(result)) {
            throw invalid();
        }
        return result;
    }

    static String write(Object value) {
        if (value instanceof Map<?, ?> map) {
            return map.entrySet().stream()
                    .map(entry -> quote(entry.getKey().toString()) + ":" + write(entry.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
        }
        if (value instanceof List<?> list) {
            return list.stream().map(Json::write).collect(Collectors.joining(",", "[", "]"));
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString();
        }
        return quote(value.toString());
    }

    private static String quote(String text) {
        StringBuilder result = new StringBuilder("\"");
        for (char character : text.toCharArray()) {
            if (character == '"' || character == '\\') {
                result.append('\\').append(character);
            } else if (character < ' ') {
                result.append("\\u%04x".formatted((int) character));
            } else {
                result.append(character);
            }
        }
        return result.append('"').toString();
    }
}
