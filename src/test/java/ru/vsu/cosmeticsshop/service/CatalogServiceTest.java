package ru.vsu.cosmeticsshop.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.domain.StockMovement;
import ru.vsu.cosmeticsshop.domain.StockMovementType;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryBrandRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryCategoryRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryStockMovementRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogServiceTest {
    private final InMemoryProductRepository products = new InMemoryProductRepository();
    private final CategoryService categories = new CategoryService(new InMemoryCategoryRepository(), products);
    private final BrandService brands = new BrandService(new InMemoryBrandRepository(), products);
    private final StockMovementService movements = new StockMovementService(new InMemoryStockMovementRepository());
    private final CatalogService catalog = new DefaultCatalogService(products, categories, brands, movements);

    @BeforeEach
    void createReferences() {
        brands.add("MINT", "Мята");
        categories.add("FACE", "Уход за лицом");
    }

    @ParameterizedTest
    @CsvSource({"' cln-01 ', 790.9, 3, 1", "CLN-01, 790.90, 0, 0", "cln-01, 790.90, 0, 2"})
    void addsValidProductAndNormalizesFields(String sku, String price, int stock, int minimumStock) {
        Product product = catalog.add(sku, " Гель ", " mint ", " face ", new BigDecimal(price), stock, minimumStock);

        assertEquals("CLN-01", product.sku());
        assertEquals("Гель", product.name());
        assertEquals("MINT", product.brandId());
        assertEquals("FACE", product.categoryId());
        assertEquals(new BigDecimal("790.90"), product.price());
        assertEquals(stock, product.stock());
        assertEquals(minimumStock, product.minimumStock());
        assertEquals(product, catalog.get("cln-01"));
        assertEquals(List.of(product), catalog.list());
        assertTrue(movements.list().isEmpty());
    }

    @ParameterizedTest
    @CsvSource(value = {
            "CLN-01,Гель,MINT,FACE,0,3,0",
            "CLN-01,Гель,MINT,FACE,-1,3,0",
            "CLN-01,Гель,MINT,FACE,79.901,3,0",
            "CLN-01,Гель,MINT,FACE,NULL,3,0",
            "CLN-01,' ',MINT,FACE,79,3,0",
            "'CLN 01',Гель,MINT,FACE,79,3,0",
            "NULL,Гель,MINT,FACE,79,3,0",
            "CLN-01,Гель,MINT,FACE,79,-1,0",
            "CLN-01,Гель,MINT,FACE,79,3,-1",
            "CLN-01,Гель,UNKNOWN,FACE,79,3,0",
            "CLN-01,Гель,MINT,UNKNOWN,79,3,0"
    }, nullValues = "NULL")
    void rejectsInvalidProducts(
            String sku, String name, String brand, String category, BigDecimal price, int stock, int minimumStock
    ) {
        assertThrows(ValidationException.class,
                () -> catalog.add(sku, name, brand, category, price, stock, minimumStock));
        assertTrue(catalog.list().isEmpty());
        assertTrue(movements.list().isEmpty());
    }

    @Test
    void preservesOriginalProductWhenSkuAlreadyExists() {
        Product original = add("CLN-01", 3, 0);

        assertThrows(ValidationException.class, () -> add(" cln-01 ", 8, 0));
        assertEquals(List.of(original), catalog.list());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CLN-01", "cln-01", " CLN-01 "})
    void findsAndDeletesByNormalizedSku(String sku) {
        Product product = add("CLN-01", 3, 0);
        assertEquals(product, catalog.get(sku));

        assertFalse(catalog.delete(sku).archived());

        assertTrue(catalog.list().isEmpty());
        assertThrows(ProductNotFoundException.class, () -> catalog.get(sku));
        assertThrows(ProductNotFoundException.class, () -> catalog.delete(sku));
        assertEquals(product, add(sku, 3, 0));
    }

    @ParameterizedTest
    @CsvSource({"6,2,4", "2,2,0", "1,2,0", "3,0,3"})
    void calculatesNonNegativeAvailableStock(int stock, int minimumStock, int expectedAvailability) {
        Product product = add("CLN-01", stock, minimumStock);

        assertEquals(expectedAvailability, catalog.availableForSale(product));
        assertEquals(stock, catalog.get("CLN-01").stock());
    }

    @ParameterizedTest
    @CsvSource({"3,0,3,0", "6,2,4,2", "6,2,1,5"})
    void sellsWithinStockLimits(int stock, int minimumStock, int quantity, int expectedStock) {
        Product original = add("CLN-01", stock, minimumStock);

        Product sold = catalog.sell("cln-01", quantity);

        assertEquals(stock, original.stock());
        assertEquals(expectedStock, sold.stock());
        assertEquals(sold, catalog.get("CLN-01"));
        assertMovement(movements.list().getFirst(), StockMovementType.SALE, quantity, stock, expectedStock);
    }

    @ParameterizedTest
    @CsvSource({"3,0,4", "3,2,2", "3,2,0", "3,2,-1", "0,0,1", "2,3,1"})
    void rejectedSaleLeavesStockAndExistingHistoryUnchanged(int stock, int minimumStock, int quantity) {
        add("CLN-01", 0, minimumStock);
        if (stock > 0) {
            catalog.restock("CLN-01", stock);
        }
        assertRejectedWithUnchangedState(() -> catalog.sell("CLN-01", quantity));
    }

    @ParameterizedTest
    @CsvSource({"0,2,1,1", "1,2,1,2", "2,2,3,5"})
    void replenishesEvenWhenStockIsBelowMinimum(int stock, int minimumStock, int quantity, int expectedStock) {
        add("CLN-01", stock, minimumStock);

        assertEquals(expectedStock, catalog.restock("CLN-01", quantity).stock());
        assertEquals(expectedStock, catalog.get("CLN-01").stock());
        assertMovement(movements.list().getFirst(), StockMovementType.RESTOCK, quantity, stock, expectedStock);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, Integer.MAX_VALUE})
    void rejectedReplenishmentLeavesStockAndHistoryUnchanged(int quantity) {
        add("CLN-01", 2, 0);
        catalog.restock("CLN-01", 1);

        assertRejectedWithUnchangedState(() -> catalog.restock("CLN-01", quantity));
    }

    @Test
    void findsStockAtOrBelowMinimumAndDistinguishesZeroStock() {
        Product zero = add("ZERO", 0, 0);
        Product below = add("BELOW", 1, 2);
        add("CLN-01", 5, 2);

        Product atMinimum = catalog.sell("CLN-01", 3);
        assertEquals(List.of(zero, below, atMinimum), catalog.listAtMinimumStock());
        assertEquals(List.of(zero), catalog.listOutOfStock());

        catalog.restock("CLN-01", 1);
        assertEquals(List.of(zero, below), catalog.listAtMinimumStock());
        assertEquals(List.of(StockMovementType.SALE, StockMovementType.RESTOCK),
                movements.list().stream().map(StockMovement::type).toList());
        assertNotEquals(movements.list().getFirst().id(), movements.list().getLast().id());
    }

    @Test
    void blocksDeletingReferencesOfActiveAndArchivedProducts() {
        add("CLN-01", 3, 0);
        assertThrows(ValidationException.class, () -> brands.delete("mint"));
        assertThrows(ValidationException.class, () -> categories.delete("face"));

        catalog.sell("CLN-01", 3);
        List<StockMovement> history = movements.list();
        Product archived = catalog.delete("CLN-01");
        assertTrue(archived.archived());

        assertTrue(catalog.list().isEmpty());
        assertTrue(catalog.listOutOfStock().isEmpty());
        assertTrue(catalog.listAtMinimumStock().isEmpty());
        assertThrows(ProductNotFoundException.class, () -> catalog.sell("CLN-01", 1));
        ValidationException duplicate = assertThrows(ValidationException.class, () -> add(" cln-01 ", 3, 0));
        assertTrue(duplicate.getMessage().contains("закреплён за архивным товаром"));
        assertThrows(ValidationException.class, () -> brands.delete("mint"));
        assertThrows(ValidationException.class, () -> categories.delete("face"));
        assertEquals(history, movements.list());
        assertEquals(archived, products.findById("CLN-01").orElseThrow());
    }

    @Test
    void removesReferencesAfterDeletingProductWithoutHistory() {
        add("CLN-01", 3, 0);
        catalog.delete("CLN-01");

        brands.delete("mint");
        categories.delete("face");

        assertTrue(brands.list().isEmpty());
        assertTrue(categories.list().isEmpty());
        assertFalse(products.existsByBrandId("MINT"));
        assertFalse(products.existsByCategoryId("FACE"));
    }

    private Product add(String sku, int stock, int minimumStock) {
        return catalog.add(sku, "Гель", "MINT", "FACE", new BigDecimal("790.00"), stock, minimumStock);
    }

    private void assertRejectedWithUnchangedState(Runnable operation) {
        Product original = catalog.get("CLN-01");
        List<StockMovement> history = movements.list();

        assertThrows(ValidationException.class, operation::run);
        assertEquals(original, catalog.get("CLN-01"));
        assertEquals(history, movements.list());
    }

    private void assertMovement(StockMovement movement, StockMovementType type, int quantity, int before, int after) {
        assertEquals("CLN-01", movement.productSku());
        assertEquals(type, movement.type());
        assertEquals(quantity, movement.quantity());
        assertEquals(before, movement.stockBefore());
        assertEquals(after, movement.stockAfter());
    }
}
