package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Category;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.CategoryRepository;
import ru.vsu.cosmeticsshop.repository.ProductRepository;

import java.util.List;

public final class CategoryService {
    private final CategoryRepository repository;
    private final ProductRepository products;

    public CategoryService(CategoryRepository repository, ProductRepository products) {
        this.repository = repository;
        this.products = products;
    }

    public Category add(String id, String name) {
        String normalizedId = CatalogFields.identifier(id, "Категория");
        String normalizedName = CatalogFields.requiredText(name, "Название");
        if (repository.findById(normalizedId).isPresent()) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Категория с кодом " + normalizedId + " уже существует.");
        }
        Category category = new Category(normalizedId, normalizedName);
        repository.insert(category);
        return category;
    }

    public Category get(String id) {
        String normalizedId = CatalogFields.identifier(id, "Категория");
        return repository.findById(normalizedId)
                .orElseThrow(() -> new ValidationException(
                    ValidationException.Kind.NOT_FOUND,
                    "Категория с кодом " + normalizedId + " не найдена."));
    }

    public List<Category> list() {
        return repository.findAll();
    }

    public void delete(String id) {
        Category category = get(id);
        if (products.existsByCategoryId(category.id())) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Удаление невозможно: с кодом " + category.id() + " связаны товары.");
        }
        repository.deleteById(category.id());
    }
}
