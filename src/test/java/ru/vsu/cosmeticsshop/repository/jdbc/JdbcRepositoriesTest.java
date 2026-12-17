package ru.vsu.cosmeticsshop.repository.jdbc;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.vsu.cosmeticsshop.domain.Brand;
import ru.vsu.cosmeticsshop.domain.Category;
import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.domain.StockMovement;
import ru.vsu.cosmeticsshop.domain.StockMovementType;
import ru.vsu.cosmeticsshop.exception.DatabaseException;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.StockMovementRepository;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.service.StockMovementService;

import ru.vsu.cosmeticsshop.web.ShopHttpServer;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("postgresql")
class JdbcRepositoriesTest {
    private static final String DATABASE_SUFFIX = "_test";
    private static final String UNIQUE_VIOLATION = "23505";
    private static final String FK_VIOLATION = "23503";
    private static final String CHECK_VIOLATION = "23514";
    private static final BigDecimal PRICE = new BigDecimal("219.90");
    private static final Instant MOVEMENT_TIME = Instant.parse("2026-01-20T09:30:00.123456Z");

    private static String url;
    private static String user;
    private static String password;

    private final String sku = "TEST-" + UUID.randomUUID();
    private JdbcDatabase database;
    private JdbcProductRepository products;
    private JdbcBrandRepository brands;
    private JdbcCategoryRepository categories;
    private JdbcStockMovementRepository movements;
    private BrandService brandService;
    private CategoryService categoryService;
    private CatalogService catalog;

    @BeforeAll
    static void protectApplicationDatabase() throws SQLException {
        url = requireEnvironment("TEST_DB_URL");
        user = requireEnvironment("TEST_DB_USER");
        password = requireEnvironment("TEST_DB_PASSWORD");
        if (url.equals(System.getenv("DB_URL"))) {
            throw new IllegalStateException("TEST_DB_URL должна указывать на отдельную тестовую базу.");
        }
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            if (!connection.getCatalog().endsWith(DATABASE_SUFFIX)) {
                throw new IllegalStateException("Имя тестовой базы должно завершаться на " + DATABASE_SUFFIX + ".");
            }
        }
    }

    @BeforeEach
    void createReferences() {
        database = new JdbcDatabase(url, user, password);
        products = new JdbcProductRepository(database);
        brands = new JdbcBrandRepository(database);
        categories = new JdbcCategoryRepository(database);
        movements = new JdbcStockMovementRepository(database);
        brandService = new BrandService(brands, products);
        categoryService = new CategoryService(categories, products);
        catalog = createCatalog(movements);
        brandService.add(sku, "Мята");
        categoryService.add(sku, "Уход за лицом");
    }

    @Test
    void concurrentHttpSalesKeepStockAndHistoryConsistent() throws Exception {
        Product product = catalog.add(sku, "Гель", sku, sku, PRICE, 3, 1);
        try (var server = new ShopHttpServer(0, catalog, brandService, categoryService,
                new StockMovementService(movements)); var client = HttpClient.newHttpClient()) {
            server.start();
            URI uri = URI.create("http://127.0.0.1:" + server.port() + "/api/products/" + sku + "/sales");
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"quantity\":2}"))
                    .build();
            var first = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            var second = client.sendAsync(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(List.of(201, 409), List.of(first.get().statusCode(), second.get().statusCode())
                    .stream().sorted().toList());
        }
        assertEquals(1, catalog.get(sku).stock());
        assertEquals(1, movements.findAll().stream()
                .filter(movement -> movement.productSku().equals(product.sku()))
                .count());
    }

    @Test
    void savesReadsUpdatesAndDeletesProduct() {
        Product initial = catalog.add(sku, "Гель d'été", sku, sku, PRICE, 4, 2);
        assertEquals(initial, products.findById(initial.sku()).orElseThrow());

        Product updated = new Product(
                initial.sku(), initial.name(), initial.brandId(), initial.categoryId(),
                new BigDecimal("240.50"), 1, 2, false
        );
        products.save(updated);
        assertEquals(updated, catalog.get(sku));
        assertTrue(catalog.listAtMinimumStock().contains(updated));

        assertEquals(updated, catalog.delete(sku));
        assertTrue(products.findById(initial.sku()).isEmpty());
        brandService.delete(sku);
        categoryService.delete(sku);
        assertTrue(brands.findById(initial.brandId()).isEmpty());
        assertTrue(categories.findById(initial.categoryId()).isEmpty());
    }

    @Test
    void preservesUniqueNormalizedSku() {
        Product initial = addProduct(4, 0);

        String lowercaseSku = initial.sku().toLowerCase(Locale.ROOT);
        assertThrows(ValidationException.class,
                () -> catalog.add(lowercaseSku, "Повтор", initial.brandId(), initial.categoryId(), PRICE, 6, 0));
        assertEquals(UNIQUE_VIOLATION, sqlState(() -> products.insert(initial)));
        assertEquals(initial, catalog.get(lowercaseSku));
    }

    @Test
    void savesAndUpdatesBrandAndCategoryWithoutReplacingDuplicateInsert() {
        String id = brandService.get(sku).id();
        Brand brand = new Brand(id, "Новый бренд");
        Category category = new Category(id, "Новая категория");
        brands.save(brand);
        categories.save(category);

        assertEquals(UNIQUE_VIOLATION, sqlState(() -> brands.insert(new Brand(id, "Дубликат"))));
        assertEquals(UNIQUE_VIOLATION, sqlState(() -> categories.insert(new Category(id, "Дубликат"))));
        assertEquals(brand, brandService.get(sku));
        assertEquals(category, categoryService.get(sku));
        assertTrue(brandService.list().contains(brand));
        assertTrue(categoryService.list().contains(category));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejectsMissingBrandOrCategoryAndBlocksParentDeletion(boolean testBrand) {
        Product initial = addProduct(4, 0);
        String missing = initial.sku() + "-MISSING";
        String brandId = testBrand ? missing : initial.brandId();
        String categoryId = testBrand ? initial.categoryId() : missing;
        Product orphan = new Product(missing, "Гель", brandId, categoryId, PRICE, 4, 0, false);

        assertEquals(FK_VIOLATION, sqlState(() -> products.insert(orphan)));
        if (testBrand) {
            assertEquals(FK_VIOLATION, sqlState(() -> brands.deleteById(initial.brandId())));
        } else {
            assertEquals(FK_VIOLATION, sqlState(() -> categories.deleteById(initial.categoryId())));
        }
        assertEquals(initial, catalog.get(sku));
    }

    @ParameterizedTest
    @CsvSource({"-1,0,1.00", "1,-1,1.00", "1,0,0.00", "1,0,-1.00", "1,0,0.001"})
    void enforcesDatabaseProductChecks(int stock, int minimumStock, BigDecimal price) {
        String id = brandService.get(sku).id();
        Product invalid = new Product(id, "Гель", id, id, price, stock, minimumStock, false);

        assertEquals(CHECK_VIOLATION, sqlState(() -> products.insert(invalid)));
        assertTrue(products.findById(id).isEmpty());
    }

    @Test
    void persistsReferencesStockHistoryAndArchiveAcrossFreshConnections() {
        Product initial = addProduct(5, 2);
        assertThrows(ValidationException.class, () -> catalog.sell(sku, 4));
        assertFalse(movements.existsByProductSku(initial.sku()));
        assertEquals(2, catalog.sell(sku, 3).stock());
        assertEquals(6, catalog.restock(sku, 4).stock());
        Product archived = catalog.delete(sku);

        JdbcDatabase reopened = new JdbcDatabase(url, user, password);
        assertEquals(new Brand(initial.brandId(), "Мята"), new JdbcBrandRepository(reopened)
                .findById(initial.brandId()).orElseThrow());
        assertEquals(new Category(initial.categoryId(), "Уход за лицом"), new JdbcCategoryRepository(reopened)
                .findById(initial.categoryId()).orElseThrow());
        assertEquals(archived, new JdbcProductRepository(reopened).findById(initial.sku()).orElseThrow());
        assertTrue(archived.archived());
        assertThrows(ProductNotFoundException.class, () -> catalog.get(sku));
        assertThrows(ValidationException.class, () -> addProduct(2, 0));
        assertThrows(ValidationException.class, () -> brandService.delete(sku));
        assertThrows(ValidationException.class, () -> categoryService.delete(sku));
        assertEquals(FK_VIOLATION, sqlState(() -> products.deleteById(initial.sku())));

        List<StockMovement> saved = history(new JdbcStockMovementRepository(reopened), initial.sku());
        assertEquals(2, saved.size());
        StockMovement sale = saved.stream().filter(movement -> movement.type() == StockMovementType.SALE)
                .findFirst().orElseThrow();
        StockMovement restock = saved.stream().filter(movement -> movement.type() == StockMovementType.RESTOCK)
                .findFirst().orElseThrow();
        assertMovement(sale, StockMovementType.SALE, 3, 5, 2);
        assertMovement(restock, StockMovementType.RESTOCK, 4, 2, 6);
    }

    @Test
    void storesMovementUuidAndInstantAndEnforcesMovementChecks() {
        Product product = addProduct(4, 0);
        UUID id = UUID.randomUUID();
        StockMovement valid = new StockMovement(id, product.sku(), StockMovementType.RESTOCK, 1, 3, 4, MOVEMENT_TIME);
        movements.append(valid);
        StockMovement invalid = new StockMovement(
                UUID.randomUUID(), product.sku(), StockMovementType.RESTOCK, 0, 4, 4, MOVEMENT_TIME
        );
        StockMovement orphan = new StockMovement(
                UUID.randomUUID(), product.sku() + "-MISSING", StockMovementType.SALE, 1, 4, 3, MOVEMENT_TIME
        );

        assertEquals(List.of(valid), history(movements, product.sku()));
        assertEquals(CHECK_VIOLATION, sqlState(() -> movements.append(invalid)));
        assertEquals(FK_VIOLATION, sqlState(() -> movements.append(orphan)));
    }

    @Test
    void rollsBackStockWhenHistoryInsertFailsInPostgresql() {
        Product initial = addProduct(5, 0);
        catalog.restock(sku, 1);
        List<StockMovement> originalHistory = history(movements, initial.sku());
        UUID duplicateId = originalHistory.getFirst().id();
        CatalogService failingCatalog = createCatalog(historyWithDuplicateId(duplicateId));

        assertEquals(UNIQUE_VIOLATION, sqlState(() -> failingCatalog.sell(sku, 2)));
        assertEquals(6, catalog.get(sku).stock());
        assertEquals(originalHistory, history(movements, initial.sku()));
    }

    private StockMovementRepository historyWithDuplicateId(UUID duplicateId) {
        return new StockMovementRepository() {
            @Override
            public void append(StockMovement movement) {
                movements.append(new StockMovement(
                        duplicateId, movement.productSku(), movement.type(), movement.quantity(),
                        movement.stockBefore(), movement.stockAfter(), movement.occurredAt()
                ));
            }

            @Override
            public List<StockMovement> findAll() {
                return movements.findAll();
            }

            @Override
            public boolean existsByProductSku(String productSku) {
                return movements.existsByProductSku(productSku);
            }
        };
    }

    private CatalogService createCatalog(StockMovementRepository historyRepository) {
        return new DefaultCatalogService(
                products, categoryService, brandService, new StockMovementService(historyRepository), database
        );
    }

    private Product addProduct(int stock, int minimumStock) {
        return catalog.add(sku, "Гель", sku, sku, PRICE, stock, minimumStock);
    }

    private static List<StockMovement> history(StockMovementRepository repository, String productSku) {
        return repository.findAll().stream()
                .filter(movement -> movement.productSku().equals(productSku))
                .toList();
    }

    private static void assertMovement(
            StockMovement movement, StockMovementType type, int quantity, int stockBefore, int stockAfter
    ) {
        assertEquals(type, movement.type());
        assertEquals(quantity, movement.quantity());
        assertEquals(stockBefore, movement.stockBefore());
        assertEquals(stockAfter, movement.stockAfter());
    }

    private static String sqlState(Runnable operation) {
        DatabaseException exception = assertThrows(DatabaseException.class, operation::run);
        return assertInstanceOf(SQLException.class, exception.getCause()).getSQLState();
    }

    private static String requireEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Укажите переменную окружения " + name + ".");
        }
        return value;
    }
}
