package ru.vsu.cosmeticsshop.domain;

import java.math.BigDecimal;

public record Product(
        String sku,
        String name,
        String brandId,
        String categoryId,
        BigDecimal price,
        int stock,
        int minimumStock,
        boolean archived
) {
}
