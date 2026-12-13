package ru.vsu.cosmeticsshop.repository;

import java.util.List;
import java.util.Optional;

public interface Repository<T, ID> {
    void save(T entity);

    default void insert(T entity) {
        save(entity);
    }

    Optional<T> findById(ID id);

    List<T> findAll();

    void deleteById(ID id);
}
