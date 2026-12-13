package ru.vsu.cosmeticsshop.repository.inmemory;

import ru.vsu.cosmeticsshop.domain.Brand;
import ru.vsu.cosmeticsshop.repository.BrandRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class InMemoryBrandRepository implements BrandRepository {
    private final Map<String, Brand> entries = new LinkedHashMap<>();

    @Override
    public void save(Brand brand) {
        entries.put(brand.id(), brand);
    }

    @Override
    public Optional<Brand> findById(String id) {
        return Optional.ofNullable(entries.get(id));
    }

    @Override
    public List<Brand> findAll() {
        return List.copyOf(entries.values());
    }

    @Override
    public boolean deleteById(String id) {
        return entries.remove(id) != null;
    }
}
