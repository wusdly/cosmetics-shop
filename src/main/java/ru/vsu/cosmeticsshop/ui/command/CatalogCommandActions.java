package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.domain.Brand;
import ru.vsu.cosmeticsshop.domain.Category;
import ru.vsu.cosmeticsshop.domain.StockMovement;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.StockMovementService;

import java.io.PrintWriter;
import java.util.List;

final class CatalogCommandActions {
    private final CategoryService categories;
    private final BrandService brands;
    private final StockMovementService movements;
    private final PrintWriter output;

    CatalogCommandActions(
            CategoryService categories, BrandService brands, StockMovementService movements, PrintWriter output
    ) {
        this.categories = categories;
        this.brands = brands;
        this.movements = movements;
        this.output = output;
    }

    void addCategory(List<String> arguments) {
        Category category = categories.add(arguments.getFirst(), arguments.getLast());
        output.println("Добавлена категория " + category.id() + ": " + category.name());
    }

    void getCategory(List<String> arguments) {
        printCategory(categories.get(arguments.getFirst()));
    }

    void listCategories() {
        List<Category> entries = categories.list();
        if (entries.isEmpty()) {
            output.println("Список категорий пуст.");
        }
        entries.forEach(this::printCategory);
    }

    void deleteCategory(List<String> arguments) {
        categories.delete(arguments.getFirst());
        output.println("Категория удалена.");
    }

    void addBrand(List<String> arguments) {
        Brand brand = brands.add(arguments.getFirst(), arguments.getLast());
        output.println("Добавлен бренд " + brand.id() + ": " + brand.name());
    }

    void getBrand(List<String> arguments) {
        printBrand(brands.get(arguments.getFirst()));
    }

    void listBrands() {
        List<Brand> entries = brands.list();
        if (entries.isEmpty()) {
            output.println("Список брендов пуст.");
        }
        entries.forEach(this::printBrand);
    }

    void deleteBrand(List<String> arguments) {
        brands.delete(arguments.getFirst());
        output.println("Бренд удалён.");
    }

    void printHistory() {
        List<StockMovement> history = movements.list();
        if (history.isEmpty()) {
            output.println("История складских операций пуста.");
            return;
        }
        for (StockMovement movement : history) {
            String operation = switch (movement.type()) {
                case SALE -> "продажа";
                case RESTOCK -> "пополнение";
            };
            output.printf("%s | %s | %s | %d шт. | %d → %d%n",
                    movement.occurredAt(), movement.productSku(), operation, movement.quantity(),
                    movement.stockBefore(), movement.stockAfter());
        }
    }

    private void printCategory(Category category) {
        output.println(category.id() + " | " + category.name());
    }

    private void printBrand(Brand brand) {
        output.println(brand.id() + " | " + brand.name());
    }
}
