package ru.vsu.cosmeticsshop.exception;

public class AppException extends RuntimeException {
    protected AppException(String message) {
        super(message);
    }
}
