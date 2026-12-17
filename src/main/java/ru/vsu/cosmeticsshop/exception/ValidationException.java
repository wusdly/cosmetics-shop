package ru.vsu.cosmeticsshop.exception;

public class ValidationException extends AppException {
    public enum Kind {
        INVALID_INPUT, NOT_FOUND, CONFLICT
    }

    private final Kind kind;

    public ValidationException(String message) {
        this(Kind.INVALID_INPUT, message);
    }

    public ValidationException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }
}
