package ru.vsu.cosmeticsshop.repository.jdbc;

import ru.vsu.cosmeticsshop.domain.Category;
import ru.vsu.cosmeticsshop.repository.CategoryRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcCategoryRepository implements CategoryRepository {
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String COLUMNS = ID + ", " + NAME;
    private static final String INSERT = "INSERT INTO categories (" + COLUMNS + ") VALUES (?, ?)";
    private static final String SAVE = INSERT + " ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name";
    private static final String FIND_BY_ID = "SELECT " + COLUMNS + " FROM categories WHERE id = ?";
    private static final String FIND_ALL = "SELECT " + COLUMNS + " FROM categories ORDER BY id";
    private static final String DELETE = "DELETE FROM categories WHERE id = ?";

    private final JdbcDatabase database;

    public JdbcCategoryRepository(JdbcDatabase database) {
        this.database = database;
    }

    @Override
    public void save(Category category) {
        write(SAVE, category);
    }

    @Override
    public void insert(Category category) {
        write(INSERT, category);
    }

    private void write(String sql, Category category) {
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, category.id());
                statement.setString(2, category.name());
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public Optional<Category> findById(String id) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(FIND_BY_ID)) {
                statement.setString(1, id);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(readCategory(rows)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Category> findAll() {
        return database.withConnection(connection -> {
            List<Category> entries = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(FIND_ALL);
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    entries.add(readCategory(rows));
                }
            }
            return List.copyOf(entries);
        });
    }

    @Override
    public void deleteById(String id) {
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(DELETE)) {
                statement.setString(1, id);
                statement.executeUpdate();
                return null;
            }
        });
    }

    private Category readCategory(ResultSet row) throws SQLException {
        return new Category(row.getString(ID), row.getString(NAME));
    }
}
