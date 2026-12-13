package ru.vsu.cosmeticsshop.repository.inmemory;

import ru.vsu.cosmeticsshop.domain.Category;
import ru.vsu.cosmeticsshop.repository.CategoryRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class InMemoryCategoryRepository implements CategoryRepository {
    private final Map<String, Category> entries = new LinkedHashMap<>();

    @Override
    public void save(Category category) {
        entries.put(category.id(), category);
    }

    @Override
    public Optional<Category> findById(String id) {
        return Optional.ofNullable(entries.get(id));
    }

    @Override
    public List<Category> findAll() {
        return List.copyOf(entries.values());
    }

    @Override
    public boolean deleteById(String id) {
        return entries.remove(id) != null;
    }
}
