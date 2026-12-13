package ru.vsu.cosmeticsshop.domain;

import java.time.Instant;
import java.util.UUID;

public record StockMovement(
        UUID id,
        String productSku,
        StockMovementType type,
        int quantity,
        int stockBefore,
        int stockAfter,
        Instant occurredAt
) {
}
