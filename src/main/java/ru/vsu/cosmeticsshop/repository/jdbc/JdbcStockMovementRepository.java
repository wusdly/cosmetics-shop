package ru.vsu.cosmeticsshop.repository.jdbc;

import ru.vsu.cosmeticsshop.domain.StockMovement;
import ru.vsu.cosmeticsshop.domain.StockMovementType;
import ru.vsu.cosmeticsshop.repository.StockMovementRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class JdbcStockMovementRepository implements StockMovementRepository {
    private static final String ID = "id";
    private static final String PRODUCT_SKU = "product_sku";
    private static final String TYPE = "type";
    private static final String QUANTITY = "quantity";
    private static final String STOCK_BEFORE = "stock_before";
    private static final String STOCK_AFTER = "stock_after";
    private static final String OCCURRED_AT = "occurred_at";
    private static final String COLUMNS = String.join(", ",
            ID, PRODUCT_SKU, TYPE, QUANTITY, STOCK_BEFORE, STOCK_AFTER, OCCURRED_AT
    );

    private static final String INSERT =
            "INSERT INTO stock_movements (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String FIND_ALL = "SELECT " + COLUMNS + " FROM stock_movements ORDER BY occurred_at, id";
    private static final String EXISTS_BY_PRODUCT =
            "SELECT EXISTS (SELECT 1 FROM stock_movements WHERE product_sku = ?)";

    private final JdbcDatabase database;

    public JdbcStockMovementRepository(JdbcDatabase database) {
        this.database = database;
    }

    @Override
    public void append(StockMovement movement) {
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(INSERT)) {
                int parameter = 1;
                statement.setObject(parameter++, movement.id());
                statement.setString(parameter++, movement.productSku());
                statement.setString(parameter++, movement.type().name());
                statement.setInt(parameter++, movement.quantity());
                statement.setInt(parameter++, movement.stockBefore());
                statement.setInt(parameter++, movement.stockAfter());
                statement.setObject(parameter, movement.occurredAt().atOffset(ZoneOffset.UTC));
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public List<StockMovement> findAll() {
        return database.withConnection(connection -> {
            List<StockMovement> movements = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(FIND_ALL);
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    movements.add(readMovement(rows));
                }
            }
            return List.copyOf(movements);
        });
    }

    @Override
    public boolean existsByProductSku(String sku) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(EXISTS_BY_PRODUCT)) {
                statement.setString(1, sku);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() && rows.getBoolean(1);
                }
            }
        });
    }

    private StockMovement readMovement(ResultSet row) throws SQLException {
        return new StockMovement(
                row.getObject(ID, UUID.class),
                row.getString(PRODUCT_SKU),
                StockMovementType.valueOf(row.getString(TYPE)),
                row.getInt(QUANTITY),
                row.getInt(STOCK_BEFORE),
                row.getInt(STOCK_AFTER),
                row.getObject(OCCURRED_AT, OffsetDateTime.class).toInstant()
        );
    }
}
