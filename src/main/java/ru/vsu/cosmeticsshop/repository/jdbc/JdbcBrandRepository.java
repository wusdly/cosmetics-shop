package ru.vsu.cosmeticsshop.repository.jdbc;

import ru.vsu.cosmeticsshop.domain.Brand;
import ru.vsu.cosmeticsshop.repository.BrandRepository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class JdbcBrandRepository implements BrandRepository {
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final String COLUMNS = ID + ", " + NAME;
    private static final String INSERT = "INSERT INTO brands (" + COLUMNS + ") VALUES (?, ?)";
    private static final String SAVE = INSERT + " ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name";
    private static final String FIND_BY_ID = "SELECT " + COLUMNS + " FROM brands WHERE id = ?";
    private static final String FIND_ALL = "SELECT " + COLUMNS + " FROM brands ORDER BY id";
    private static final String DELETE = "DELETE FROM brands WHERE id = ?";

    private final JdbcDatabase database;

    public JdbcBrandRepository(JdbcDatabase database) {
        this.database = database;
    }

    @Override
    public void save(Brand brand) {
        write(SAVE, brand);
    }

    @Override
    public void insert(Brand brand) {
        write(INSERT, brand);
    }

    private void write(String sql, Brand brand) {
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, brand.id());
                statement.setString(2, brand.name());
                statement.executeUpdate();
                return null;
            }
        });
    }

    @Override
    public Optional<Brand> findById(String id) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(FIND_BY_ID)) {
                statement.setString(1, id);
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? Optional.of(readBrand(rows)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Brand> findAll() {
        return database.withConnection(connection -> {
            List<Brand> entries = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(FIND_ALL);
                 ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    entries.add(readBrand(rows));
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

    private Brand readBrand(ResultSet row) throws SQLException {
        return new Brand(row.getString(ID), row.getString(NAME));
    }
}
