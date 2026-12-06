package ru.vsu.cosmeticsshop.domain;

import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.util.StringUtils;

import java.math.BigDecimal;
import java.util.Locale;

public record Product(String sku, String name, String brand, BigDecimal price, int stock) {
    private static final int PRICE_SCALE = 2;

    public Product {
        sku = normalizeSku(sku);
        if (StringUtils.isNullOrBlank(name) || StringUtils.isNullOrBlank(brand)) {
            throw new ValidationException("Укажите название и бренд товара.");
        }
        name = name.strip();
        brand = brand.strip();
        if (price == null || price.signum() <= 0 || price.scale() > PRICE_SCALE) {
            throw new ValidationException("Цена должна быть положительной, с точностью до двух знаков после точки.");
        }
        price = price.setScale(PRICE_SCALE);
        if (stock < 0) {
            throw new ValidationException("Остаток не может быть отрицательным.");
        }
    }

    public static String normalizeSku(String sku) {
        if (StringUtils.isNullOrBlank(sku)) {
            throw new ValidationException("Укажите артикул товара.");
        }
        String normalized = sku.strip().toUpperCase(Locale.ROOT);
        if (normalized.codePoints().anyMatch(Character::isWhitespace)) {
            throw new ValidationException("Артикул должен состоять из одного слова.");
        }
        return normalized;
    }

    public StockStatus stockStatus() {
        return stock == 0 ? StockStatus.OUT_OF_STOCK : StockStatus.IN_STOCK;
    }

    public Product sell(int quantity) {
        requirePositiveQuantity(quantity);
        if (quantity > stock) {
            throw new ValidationException("Недостаточно товара. Доступно: " + stock + ".");
        }
        return new Product(sku, name, brand, price, stock - quantity);
    }

    public Product restock(int quantity) {
        requirePositiveQuantity(quantity);
        if (quantity > Integer.MAX_VALUE - stock) {
            throw new ValidationException("После пополнения остаток превышает допустимый максимум.");
        }
        return new Product(sku, name, brand, price, stock + quantity);
    }

    private static void requirePositiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new ValidationException("Количество должно быть больше нуля.");
        }
    }
}
