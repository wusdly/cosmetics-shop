package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Product;

import java.math.BigDecimal;
import java.util.List;

public interface CatalogService {
    Product add(String sku, String name, String brandId, String categoryId, BigDecimal price,
                int stock, int minimumStock);

    Product get(String sku);

    List<Product> list();

    void delete(String sku);

    Product sell(String sku, int quantity);

    Product restock(String sku, int quantity);

    List<Product> listOutOfStock();

    List<Product> listAtMinimumStock();
}
