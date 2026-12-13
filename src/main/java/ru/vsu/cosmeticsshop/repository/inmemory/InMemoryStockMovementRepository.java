package ru.vsu.cosmeticsshop.repository.inmemory;

import ru.vsu.cosmeticsshop.domain.StockMovement;
import ru.vsu.cosmeticsshop.repository.StockMovementRepository;

import java.util.ArrayList;
import java.util.List;

public final class InMemoryStockMovementRepository implements StockMovementRepository {
    private final List<StockMovement> movements = new ArrayList<>();

    @Override
    public void append(StockMovement movement) {
        movements.add(movement);
    }

    @Override
    public List<StockMovement> findAll() {
        return List.copyOf(movements);
    }

    @Override
    public boolean existsByProductSku(String sku) {
        return movements.stream().anyMatch(movement -> movement.productSku().equals(sku));
    }
}
