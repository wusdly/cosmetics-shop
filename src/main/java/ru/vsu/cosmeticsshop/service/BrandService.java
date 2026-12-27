package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Brand;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.BrandRepository;
import ru.vsu.cosmeticsshop.repository.ProductRepository;

import java.util.List;

public final class BrandService {
    private final BrandRepository repository;
    private final ProductRepository products;

    public BrandService(BrandRepository repository, ProductRepository products) {
        this.repository = repository;
        this.products = products;
    }

    public Brand add(String id, String name) {
        String normalizedId = CatalogFields.identifier(id, "Бренд");
        String normalizedName = CatalogFields.requiredText(name, "Название");
        if (repository.findById(normalizedId).isPresent()) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Бренд с кодом " + normalizedId + " уже существует.");
        }
        Brand brand = new Brand(normalizedId, normalizedName);
        repository.insert(brand);
        return brand;
    }

    public Brand get(String id) {
        String normalizedId = CatalogFields.identifier(id, "Бренд");
        return repository.findById(normalizedId)
                .orElseThrow(() -> new ValidationException(
                    ValidationException.Kind.NOT_FOUND,
                    "Бренд с кодом " + normalizedId + " не найден."));
    }

    public List<Brand> list() {
        return repository.findAll();
    }

    public void delete(String id) {
        Brand brand = get(id);
        if (products.existsByBrandId(brand.id())) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Удаление невозможно: с кодом " + brand.id() + " связаны товары.");
        }
        repository.deleteById(brand.id());
    }
}
