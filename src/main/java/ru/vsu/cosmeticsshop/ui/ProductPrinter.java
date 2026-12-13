package ru.vsu.cosmeticsshop.ui;

import ru.vsu.cosmeticsshop.domain.Product;

import java.io.PrintWriter;
import java.util.List;

public final class ProductPrinter {
    private final PrintWriter output;

    public ProductPrinter(PrintWriter output) {
        this.output = output;
    }

    public void printCard(Product product) {
        output.println("Артикул: " + product.sku());
        output.println("Название: " + product.name());
        output.println("Код бренда: " + product.brandId());
        output.println("Код категории: " + product.categoryId());
        output.println("Цена: " + product.price().toPlainString() + " руб.");
        output.println("Остаток: " + product.stock() + " шт. (" + availability(product) + ")");
        output.println("Минимальный остаток: " + product.minimumStock() + " шт.");
    }

    public void printList(List<Product> products, String emptyMessage) {
        if (products.isEmpty()) {
            output.println(emptyMessage);
            return;
        }
        for (Product product : products) {
            output.printf("%s | %s | %s | %s | %s руб. | %d шт. (%s) | минимум: %d%n",
                    product.sku(), product.name(), product.brandId(), product.categoryId(),
                    product.price().toPlainString(), product.stock(), availability(product), product.minimumStock());
        }
    }

    public void printStock(Product product) {
        output.println("Остаток " + product.sku() + ": " + product.stock() + " шт.");
    }

    private String availability(Product product) {
        return product.stock() == 0 ? "нет в наличии" : "в наличии";
    }
}
