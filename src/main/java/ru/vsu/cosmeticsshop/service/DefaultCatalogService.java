package ru.vsu.cosmeticsshop.service;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.domain.StockMovementType;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.repository.ProductRepository;
import ru.vsu.cosmeticsshop.repository.TransactionRunner;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

public final class DefaultCatalogService implements CatalogService {
    private static final int PRICE_SCALE = 2;

    private final ProductRepository repository;
    private final CategoryService categories;
    private final BrandService brands;
    private final StockMovementService movements;
    private final TransactionRunner transactions;

    public DefaultCatalogService(
            ProductRepository repository, CategoryService categories, BrandService brands,
            StockMovementService movements
    ) {
        this(repository, categories, brands, movements, Supplier::get);
    }

    public DefaultCatalogService(
            ProductRepository repository, CategoryService categories, BrandService brands,
            StockMovementService movements, TransactionRunner transactions
    ) {
        this.repository = repository;
        this.categories = categories;
        this.brands = brands;
        this.movements = movements;
        this.transactions = transactions;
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
        repository.findById(normalizedSku).ifPresent(this::rejectDuplicateSku);
        Product product = new Product(
                normalizedSku, normalizedName, brands.get(brandId).id(), categories.get(categoryId).id(),
                normalizedPrice, stock, minimumStock, false
        );
        repository.insert(product);
        return product;
    }

    @Override
    public Product get(String sku) {
        return findActiveProduct(sku, repository::findById);
    }

    @Override
    public Product getIncludingArchived(String sku) {
        String normalizedSku = CatalogFields.identifier(sku, "Артикул");
        return repository.findById(normalizedSku).orElseThrow(() -> new ProductNotFoundException(normalizedSku));
    }

    @Override
    public List<Product> list() {
        return repository.findAll().stream()
                .filter(product -> !product.archived())
                .toList();
    }

    @Override
    public List<Product> listArchived() {
        return repository.findAll().stream()
                .filter(Product::archived)
                .toList();
    }

    @Override
    public Product delete(String sku) {
        return transactions.inTransaction(() -> deleteLockedProduct(getForUpdate(sku)));
    }

    private Product deleteLockedProduct(Product product) {
        if (movements.hasHistory(product.sku())) {
            Product archived = withStock(product, product.stock(), true);
            repository.save(archived);
            return archived;
        }
        repository.deleteById(product.sku());
        return product;
    }

    @Override
    public int availableForSale(Product product) {
        return Math.max(0, product.stock() - product.minimumStock());
    }

    @Override
    public Product sell(String sku, int quantity) {
        requirePositiveQuantity(quantity);
        return transactions.inTransaction(() -> sellLockedProduct(getForUpdate(sku), quantity));
    }

    private Product sellLockedProduct(Product product, int quantity) {
        int available = availableForSale(product);
        if (quantity > product.stock()) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Недостаточно товара. Доступно для продажи: " + available + " шт.");
        }
        if (quantity > available) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Продажа снизит остаток ниже минимального. Доступно для продажи: " + available + " шт."
            );
        }
        return applyMovement(product, StockMovementType.SALE, quantity, product.stock() - quantity);
    }

    @Override
    public Product restock(String sku, int quantity) {
        requirePositiveQuantity(quantity);
        return transactions.inTransaction(() -> restockLockedProduct(getForUpdate(sku), quantity));
    }

    private Product restockLockedProduct(Product product, int quantity) {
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
                .filter(product -> availableForSale(product) == 0)
                .toList();
    }

    private Product getForUpdate(String sku) {
        return findActiveProduct(sku, repository::findByIdForUpdate);
    }

    private Product findActiveProduct(String sku, Function<String, Optional<Product>> find) {
        String normalizedSku = CatalogFields.identifier(sku, "Артикул");
        return find.apply(normalizedSku)
                .filter(product -> !product.archived())
                .orElseThrow(() -> new ProductNotFoundException(normalizedSku));
    }

    private Product applyMovement(Product product, StockMovementType type, int quantity, int stockAfter) {
        Product updated = withStock(product, stockAfter, false);
        repository.save(updated);
        movements.record(product.sku(), type, quantity, product.stock(), stockAfter);
        return updated;
    }

    private void rejectDuplicateSku(Product product) {
        if (product.archived()) {
            throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Артикул " + product.sku()
                    + " закреплён за архивным товаром с сохранённой историей.");
        }
        throw new ValidationException(
                    ValidationException.Kind.CONFLICT,
                    "Артикул " + product.sku() + " уже используется.");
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
