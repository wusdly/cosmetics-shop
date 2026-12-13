package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.StockMovement;
import ru.vsu.cosmeticsshop.domain.StockMovementType;
import ru.vsu.cosmeticsshop.repository.StockMovementRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class StockMovementService {
    private final StockMovementRepository repository;

    public StockMovementService(StockMovementRepository repository) {
        this.repository = repository;
    }

    void record(String sku, StockMovementType type, int quantity, int stockBefore, int stockAfter) {
        repository.append(new StockMovement(
                UUID.randomUUID(), sku, type, quantity, stockBefore, stockAfter, Instant.now()
        ));
    }

    boolean hasHistory(String sku) {
        return repository.existsByProductSku(sku);
    }

    public List<StockMovement> list() {
        return repository.findAll();
    }
}
