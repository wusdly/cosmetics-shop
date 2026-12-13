package ru.vsu.cosmeticsshop.ui;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.service.CatalogService;

import java.io.PrintWriter;
import java.util.List;

public final class ProductPrinter {
    private final PrintWriter output;
    private final CatalogService catalog;

    public ProductPrinter(PrintWriter output, CatalogService catalog) {
        this.output = output;
        this.catalog = catalog;
    }

    public void printCard(Product product) {
        output.println("Артикул: " + product.sku());
        output.println("Название: " + product.name());
        output.println("Код бренда: " + product.brandId());
        output.println("Код категории: " + product.categoryId());
        output.println("Цена: " + product.price().toPlainString() + " руб.");
        output.println("Остаток: " + product.stock() + " шт. (" + availability(product) + ")");
        output.println("Минимальный остаток: " + product.minimumStock() + " шт.");
        printAvailableStock(product);
    }

    public void printList(List<Product> products, String emptyMessage) {
        if (products.isEmpty()) {
            output.println(emptyMessage);
            return;
        }
        for (Product product : products) {
            output.printf("%s | %s | %s | %s | %s руб. | остаток: %d шт. (%s) | минимум: %d | к продаже: %d шт.%n",
                    product.sku(), product.name(), product.brandId(), product.categoryId(),
                    product.price().toPlainString(), product.stock(), availability(product), product.minimumStock(),
                    catalog.availableForSale(product));
        }
    }

    public void printStock(Product product) {
        output.println("Остаток " + product.sku() + ": " + product.stock() + " шт.");
        printAvailableStock(product);
    }

    private void printAvailableStock(Product product) {
        output.println("Доступно для продажи: " + catalog.availableForSale(product) + " шт.");
    }

    private String availability(Product product) {
        return product.stock() == 0 ? "нет в наличии" : "в наличии";
    }
}
