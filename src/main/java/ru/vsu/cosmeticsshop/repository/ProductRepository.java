package ru.vsu.cosmeticsshop.repository;

import ru.vsu.cosmeticsshop.domain.Product;

public interface ProductRepository extends Repository<Product, String> {
    boolean existsByCategoryId(String categoryId);

    boolean existsByBrandId(String brandId);
}
