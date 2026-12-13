package ru.vsu.cosmeticsshop.service;

import org.junit.jupiter.api.Test;
import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.domain.StockStatus;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogServiceTest {
    private final CatalogService catalog = new DefaultCatalogService(new InMemoryProductRepository());

    @Test
    void findsAndDeletesProductByNormalizedSku() {
        Product product = catalog.add(product("CLN-01", 3));

        assertEquals(product, catalog.get(" cln-01 "));
        assertEquals(List.of(product), catalog.list());

        catalog.delete("cln-01");
        assertTrue(catalog.list().isEmpty());
        assertThrows(ProductNotFoundException.class, () -> catalog.get("CLN-01"));
        assertThrows(ProductNotFoundException.class, () -> catalog.delete("CLN-01"));
    }

    @Test
    void preservesOriginalProductWhenSkuAlreadyExists() {
        Product original = catalog.add(product("CLN-01", 3));

        assertThrows(ValidationException.class, () -> catalog.add(product("cln-01", 8)));
        assertEquals(List.of(original), catalog.list());
    }

    @Test
    void changesAvailabilityAsStockIsSoldAndReplenished() {
        Product original = catalog.add(product("CLN-01", 3));
        Product initiallyUnavailable = catalog.add(product("CLN-02", 0));

        Product soldOut = catalog.sell("cln-01", 3);
        assertEquals(3, original.stock());
        assertEquals(0, soldOut.stock());
        assertEquals(StockStatus.OUT_OF_STOCK, soldOut.stockStatus());
        assertEquals(List.of(soldOut, initiallyUnavailable), catalog.listOutOfStock());

        Product replenished = catalog.restock("CLN-01", 5);
        assertEquals(5, replenished.stock());
        assertEquals(StockStatus.IN_STOCK, replenished.stockStatus());
        assertEquals(replenished, catalog.get("CLN-01"));
        assertEquals(List.of(initiallyUnavailable), catalog.listOutOfStock());
    }

    @Test
    void leavesStockUnchangedWhenSaleOrReplenishmentIsInvalid() {
        Product original = catalog.add(product("CLN-01", 3));

        assertThrows(ValidationException.class, () -> catalog.sell("CLN-01", 4));
        assertThrows(ValidationException.class, () -> catalog.sell("CLN-01", 0));
        assertThrows(ValidationException.class, () -> catalog.restock("CLN-01", -1));
        assertThrows(ValidationException.class, () -> catalog.restock("CLN-01", Integer.MAX_VALUE));
        assertEquals(original, catalog.get("CLN-01"));
    }

    private Product product(String sku, int stock) {
        return new Product(sku, "Гель", "Мята", new BigDecimal("790.00"), stock);
    }
}
