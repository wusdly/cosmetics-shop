package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.ProductRepository;

import java.util.List;

public final class DefaultCatalogService implements CatalogService {
    private final ProductRepository repository;

    public DefaultCatalogService(ProductRepository repository) {
        this.repository = repository;
    }

    @Override
    public Product add(Product product) {
        if (repository.findById(product.sku()).isPresent()) {
            throw new ValidationException("Артикул " + product.sku() + " уже используется.");
        }
        repository.save(product);
        return product;
    }

    @Override
    public Product get(String sku) {
        String normalizedSku = Product.normalizeSku(sku);
        return repository.findById(normalizedSku)
                .orElseThrow(() -> new ProductNotFoundException(normalizedSku));
    }

    @Override
    public List<Product> list() {
        return repository.findAll();
    }

    @Override
    public void delete(String sku) {
        String normalizedSku = Product.normalizeSku(sku);
        if (!repository.deleteById(normalizedSku)) {
            throw new ProductNotFoundException(normalizedSku);
        }
    }
}
