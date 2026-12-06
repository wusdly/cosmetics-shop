package ru.vsu.cosmeticsshop.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.vsu.cosmeticsshop.exception.ValidationException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductTest {
    @Test
    void normalizesCatalogFields() {
        Product product = new Product(" cln-01 ", " Гель ", " Мята ", new BigDecimal("790.9"), 3);

        assertEquals("CLN-01", product.sku());
        assertEquals("Гель", product.name());
        assertEquals("Мята", product.brand());
        assertEquals(new BigDecimal("790.90"), product.price());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "79.901"})
    void rejectsInvalidPrice(String price) {
        assertThrows(ValidationException.class,
                () -> new Product("CLN-01", "Гель", "Мята", new BigDecimal(price), 3));
    }

    @Test
    void rejectsBlankNameAndBrand() {
        assertThrows(ValidationException.class,
                () -> new Product("CLN-01", " ", "Мята", BigDecimal.ONE, 3));
        assertThrows(ValidationException.class,
                () -> new Product("CLN-01", "Гель", null, BigDecimal.ONE, 3));
    }

    @Test
    void rejectsInvalidSkuAndNegativeInitialStock() {
        assertThrows(ValidationException.class,
                () -> new Product("CLN 01", "Гель", "Мята", BigDecimal.ONE, 3));
        assertThrows(ValidationException.class,
                () -> new Product("CLN-01", "Гель", "Мята", BigDecimal.ONE, -1));
    }
}
