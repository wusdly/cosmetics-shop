package ru.vsu.cosmeticsshop.repository;

import ru.vsu.cosmeticsshop.domain.StockMovement;

import java.util.List;

public interface StockMovementRepository {
    void append(StockMovement movement);

    List<StockMovement> findAll();

    boolean existsByProductSku(String sku);
}
