package ru.vsu.cosmeticsshop.repository.inmemory;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.repository.ProductRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class InMemoryProductRepository implements ProductRepository {
    private final Map<String, Product> products = new LinkedHashMap<>();

    @Override
    public void save(Product product) {
        products.put(product.sku(), product);
    }

    @Override
    public Optional<Product> findById(String sku) {
        return Optional.ofNullable(products.get(sku));
    }

    @Override
    public List<Product> findAll() {
        return List.copyOf(products.values());
    }

    @Override
    public boolean deleteById(String sku) {
        return products.remove(sku) != null;
    }

    @Override
    public boolean existsByCategoryId(String categoryId) {
        return products.values().stream().anyMatch(product -> product.categoryId().equals(categoryId));
    }

    @Override
    public boolean existsByBrandId(String brandId) {
        return products.values().stream().anyMatch(product -> product.brandId().equals(brandId));
    }
}
