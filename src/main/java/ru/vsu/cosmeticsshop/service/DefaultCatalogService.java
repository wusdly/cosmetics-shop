package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.domain.StockMovementType;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.ProductRepository;

import java.math.BigDecimal;
import java.util.List;

public final class DefaultCatalogService implements CatalogService {
    private static final int PRICE_SCALE = 2;

    private final ProductRepository repository;
    private final CategoryService categories;
    private final BrandService brands;
    private final StockMovementService movements;

    public DefaultCatalogService(
            ProductRepository repository, CategoryService categories, BrandService brands,
            StockMovementService movements
    ) {
        this.repository = repository;
        this.categories = categories;
        this.brands = brands;
        this.movements = movements;
    }

    @Override
    public Product add(String sku, String name, String brandId, String categoryId, BigDecimal price,
                       int stock, int minimumStock) {
        String normalizedSku = CatalogFields.identifier(sku, "Артикул");
        String normalizedName = CatalogFields.requiredText(name, "Название товара");
        BigDecimal normalizedPrice = normalizePrice(price);
        if (stock < 0 || minimumStock < 0) {
            throw new ValidationException("Остаток и минимальный остаток не могут быть отрицательными.");
        }
        if (repository.findById(normalizedSku).isPresent()) {
            throw new ValidationException("Артикул " + normalizedSku + " уже используется.");
        }
        Product product = new Product(
                normalizedSku, normalizedName, brands.get(brandId).id(), categories.get(categoryId).id(),
                normalizedPrice, stock, minimumStock, false
        );
        repository.save(product);
        return product;
    }

    @Override
    public Product get(String sku) {
        String normalizedSku = CatalogFields.identifier(sku, "Артикул");
        return repository.findById(normalizedSku)
                .filter(product -> !product.archived())
                .orElseThrow(() -> new ProductNotFoundException(normalizedSku));
    }

    @Override
    public List<Product> list() {
        return repository.findAll().stream()
                .filter(product -> !product.archived())
                .toList();
    }

    @Override
    public void delete(String sku) {
        Product product = get(sku);
        if (movements.hasHistory(product.sku())) {
            repository.save(withStock(product, product.stock(), true));
        } else {
            repository.deleteById(product.sku());
        }
    }

    @Override
    public Product sell(String sku, int quantity) {
        requirePositiveQuantity(quantity);
        Product product = get(sku);
        if (quantity > product.stock()) {
            throw new ValidationException("Недостаточно товара. Доступно: " + product.stock() + ".");
        }
        int remainingStock = product.stock() - quantity;
        if (remainingStock < product.minimumStock()) {
            throw new ValidationException("Продажа снизит остаток ниже минимального: " + product.minimumStock() + ".");
        }
        return applyMovement(product, StockMovementType.SALE, quantity, remainingStock);
    }

    @Override
    public Product restock(String sku, int quantity) {
        requirePositiveQuantity(quantity);
        Product product = get(sku);
        if (quantity > Integer.MAX_VALUE - product.stock()) {
            throw new ValidationException("После пополнения остаток превышает допустимый максимум.");
        }
        return applyMovement(product, StockMovementType.RESTOCK, quantity, product.stock() + quantity);
    }

    @Override
    public List<Product> listOutOfStock() {
        return list().stream()
                .filter(product -> product.stock() == 0)
                .toList();
    }

    @Override
    public List<Product> listAtMinimumStock() {
        return list().stream()
                .filter(product -> product.stock() <= product.minimumStock())
                .toList();
    }

    private Product applyMovement(Product product, StockMovementType type, int quantity, int stockAfter) {
        Product updated = withStock(product, stockAfter, false);
        repository.save(updated);
        movements.record(product.sku(), type, quantity, product.stock(), stockAfter);
        return updated;
    }

    private Product withStock(Product product, int stock, boolean archived) {
        return new Product(product.sku(), product.name(), product.brandId(), product.categoryId(),
                product.price(), stock, product.minimumStock(), archived);
    }

    private BigDecimal normalizePrice(BigDecimal price) {
        if (price == null || price.signum() <= 0 || price.scale() > PRICE_SCALE) {
            throw new ValidationException("Укажите положительную цену с точностью до двух знаков после точки.");
        }
        return price.setScale(PRICE_SCALE);
    }

    private void requirePositiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new ValidationException("Количество должно быть больше нуля.");
        }
    }
}
