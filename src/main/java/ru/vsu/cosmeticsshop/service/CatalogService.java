package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Product;

import java.util.List;

public interface CatalogService {
    Product add(Product product);

    Product get(String sku);

    List<Product> list();

    void delete(String sku);

    Product sell(String sku, int quantity);

    Product restock(String sku, int quantity);

    List<Product> listOutOfStock();
}
