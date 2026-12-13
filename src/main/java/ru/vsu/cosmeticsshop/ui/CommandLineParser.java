package ru.vsu.cosmeticsshop.ui;

import ru.vsu.cosmeticsshop.exception.ValidationException;

import java.util.ArrayList;
import java.util.List;

final class CommandLineParser {
    List<String> parse(String line) {
        List<String> tokens = new ArrayList<>();
        int position = 0;
        while (position < line.length()) {
            char current = line.charAt(position);
            if (Character.isWhitespace(current)) {
                position++;
            } else if (current == '"') {
                int closingQuote = findClosingQuote(line, position);
                tokens.add(line.substring(position + 1, closingQuote));
                position = closingQuote + 1;
            } else {
                int end = findTokenEnd(line, position);
                tokens.add(line.substring(position, end));
                position = end;
            }
        }
        return tokens;
    }

    private int findClosingQuote(String line, int start) {
        int closingQuote = line.indexOf('"', start + 1);
        if (closingQuote < 0) {
            throw new ValidationException("Закройте кавычки в аргументе.");
        }
        int nextPosition = closingQuote + 1;
        if (nextPosition < line.length() && !Character.isWhitespace(line.charAt(nextPosition))) {
            throw new ValidationException("После закрывающей кавычки нужен пробел.");
        }
        return closingQuote;
    }

    private int findTokenEnd(String line, int start) {
        int end = start;
        while (end < line.length() && !Character.isWhitespace(line.charAt(end))) {
            if (line.charAt(end) == '"') {
                throw new ValidationException("Заключите весь аргумент в кавычки.");
            }
            end++;
        }
        return end;
    }
}
