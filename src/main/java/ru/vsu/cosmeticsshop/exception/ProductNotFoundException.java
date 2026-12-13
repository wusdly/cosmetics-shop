package ru.vsu.cosmeticsshop.exception;

public class ProductNotFoundException extends AppException {
    public ProductNotFoundException(String sku) {
        super("Товар с артикулом " + sku + " не найден.");
    }
}
