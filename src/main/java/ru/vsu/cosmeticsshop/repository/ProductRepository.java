package ru.vsu.cosmeticsshop.repository;

import ru.vsu.cosmeticsshop.domain.Product;

import java.util.Optional;

public interface ProductRepository extends Repository<Product, String> {
    default Optional<Product> findByIdForUpdate(String sku) {
        return findById(sku);
    }

    boolean existsByCategoryId(String categoryId);

    boolean existsByBrandId(String brandId);
}
