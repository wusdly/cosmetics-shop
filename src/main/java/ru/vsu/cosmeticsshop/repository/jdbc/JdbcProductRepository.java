package ru.vsu.cosmeticsshop.repository.jdbc;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.repository.ProductRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcProductRepository implements ProductRepository {
    private static final String SKU = "sku";
    private static final String NAME = "name";
    private static final String BRAND_ID = "brand_id";
    private static final String CATEGORY_ID = "category_id";
    private static final String PRICE = "price";
    private static final String STOCK = "stock";
    private static final String MINIMUM_STOCK = "minimum_stock";
    private static final String ARCHIVED = "archived";
    private static final String COLUMNS = String.join(", ",
            SKU, NAME, BRAND_ID, CATEGORY_ID, PRICE, STOCK, MINIMUM_STOCK, ARCHIVED
    );

    private static final String INSERT = "INSERT INTO products (" + COLUMNS + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SAVE = INSERT + """

             ON CONFLICT (sku) DO UPDATE SET
                 name = EXCLUDED.name,
                 brand_id = EXCLUDED.brand_id,
                 category_id = EXCLUDED.category_id,
                 price = EXCLUDED.price,
                 stock = EXCLUDED.stock,
                 minimum_stock = EXCLUDED.minimum_stock,
                 archived = EXCLUDED.archived
            """;
    private static final String FIND_BY_ID = "SELECT " + COLUMNS + " FROM products WHERE sku = ?";
    private static final String FIND_BY_ID_FOR_UPDATE = FIND_BY_ID + " FOR UPDATE";
    private static final String FIND_ALL = "SELECT " + COLUMNS + " FROM products ORDER BY sku";
    private static final String DELETE = "DELETE FROM products WHERE sku = ?";
    private static final String EXISTS_BY_BRAND = "SELECT EXISTS (SELECT 1 FROM products WHERE brand_id = ?)";
    private static final String EXISTS_BY_CATEGORY = "SELECT EXISTS (SELECT 1 FROM products WHERE category_id = ?)";

    private final JdbcDatabase database;

    public JdbcProductRepository(JdbcDatabase database) {
        this.database = database;
    }

    @Override
    public void insert(Product product) {
        writeProduct(INSERT, product);
    }

    @Override
    public void save(Product product) {
        writeProduct(SAVE, product);
    }

    @Override
    public Optional<Product> findById(String sku) {
        return findProduct(FIND_BY_ID, sku);
    }

    @Override
    public Optional<Product> findByIdForUpdate(String sku) {
        database.requireTransaction();
        return findProduct(FIND_BY_ID_FOR_UPDATE, sku);
    }

    @Override
    public List<Product> findAll() {
        return database.withConnection(connection -> {
            List<Product> products = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(FIND_ALL);
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    products.add(readProduct(rows));
                }
            }
            return List.copyOf(products);
        });
    }

    @Override
    public void deleteById(String sku) {
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(DELETE)) {
                statement.setString(1, sku);
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public boolean existsByBrandId(String brandId) {
        return exists(EXISTS_BY_BRAND, brandId);
    }

    @Override
    public boolean existsByCategoryId(String categoryId) {
        return exists(EXISTS_BY_CATEGORY, categoryId);
    }

    private void writeProduct(String sql, Product product) {
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                int parameter = 1;
                statement.setString(parameter++, product.sku());
                statement.setString(parameter++, product.name());
                statement.setString(parameter++, product.brandId());
                statement.setString(parameter++, product.categoryId());
                statement.setBigDecimal(parameter++, product.price());
                statement.setInt(parameter++, product.stock());
                statement.setInt(parameter++, product.minimumStock());
                statement.setBoolean(parameter, product.archived());
                statement.executeUpdate();
                return null;
            }
        });
    }

    private Optional<Product> findProduct(String sql, String sku) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, sku);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(readProduct(rows)) : Optional.empty();
                }
            }
        });
    }

    private boolean exists(String sql, String id) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, id);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() && rows.getBoolean(1);
                }
            }
        });
    }

    private Product readProduct(ResultSet row) throws SQLException {
        return new Product(
                row.getString(SKU), row.getString(NAME), row.getString(BRAND_ID), row.getString(CATEGORY_ID),
                row.getBigDecimal(PRICE), row.getInt(STOCK), row.getInt(MINIMUM_STOCK), row.getBoolean(ARCHIVED)
        );
    }
}
