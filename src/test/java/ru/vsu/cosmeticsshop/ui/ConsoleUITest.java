package ru.vsu.cosmeticsshop.ui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryBrandRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryCategoryRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryStockMovementRepository;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.service.StockMovementService;
import ru.vsu.cosmeticsshop.ui.command.Command;
import ru.vsu.cosmeticsshop.ui.command.CommandFactory;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleUITest {
    @Test
    void runsCatalogCommandsWithQuotedArgumentsAndStopsAfterExit() {
        String output = runConsole("""
                help
                brand-add MINT "Мята и ромашка"
                brand-get mint
                brand-list
                category-add FACE "Уход за лицом"
                category-get face
                category-list
                stock-history
                product-add CLN-01 "Гель для умывания" MINT FACE 790.00 3 1
                product-list
                product-get cln-01
                product-sell CLN-01 3
                product-sell CLN-01 2
                product-at-minimum
                product-restock CLN-01 5
                product-at-minimum
                product-out-of-stock
                stock-history
                product-delete CLN-01
                product-add cln-01 "Повтор" MINT FACE 100.00 1 0
                product-get CLN-01
                brand-delete MINT
                category-delete FACE
                brand-add OTHER Другой
                category-add HAIR Волосы
                brand-delete OTHER
                category-delete HAIR
                exit
                unexpected-command
                """);

        assertTrue(output.contains("product-out-of-stock"));
        assertTrue(output.contains("MINT | Мята и ромашка"));
        assertTrue(output.contains("FACE | Уход за лицом"));
        assertTrue(output.contains("CLN-01 | Гель для умывания | MINT | FACE"));
        assertTrue(output.contains("Минимальный остаток: 1 шт."));
        assertTrue(output.contains("Доступно для продажи: 2 шт."));
        assertTrue(output.contains("остаток: 1 шт. (в наличии) | минимум: 1 | к продаже: 0 шт."));
        assertTrue(output.contains("Продажа снизит остаток ниже минимального"));
        assertTrue(output.contains("Остаток CLN-01: 1 шт."));
        assertTrue(output.contains("Остаток CLN-01: 6 шт."));
        assertTrue(output.contains("Нет товаров на минимуме или ниже."));
        assertTrue(output.contains("Нет товаров с нулевым остатком."));
        assertTrue(output.contains("История складских операций пуста."));
        assertTrue(output.contains("CLN-01 | продажа | 2 шт. | 3 → 1"));
        assertTrue(output.contains("CLN-01 | пополнение | 5 шт. | 1 → 6"));
        assertTrue(output.contains("Товар исключён из каталога и архивирован."));
        assertTrue(output.contains("История складских операций сохранена."));
        assertTrue(output.contains("Артикул CLN-01 закреплён за архивным товаром"));
        assertTrue(output.contains("Товар с артикулом CLN-01 не найден."));
        assertTrue(output.contains("с кодом MINT связаны товары"));
        assertTrue(output.contains("с кодом FACE связаны товары"));
        assertTrue(output.contains("Бренд удалён."));
        assertTrue(output.contains("Категория удалена."));
        assertTrue(output.contains("До свидания!"));
        assertFalse(output.contains("Неизвестная команда"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "unknown | Неизвестная команда",
            "product-get | Формат команды: product-get <артикул>",
            "product-list extra | Формат команды: product-list",
            "product-add CLN-01 \"Гель | Закройте кавычки",
            "product-add CLN-01 \"Гель\"extra | После закрывающей кавычки нужен пробел",
            "product-add CLN-01 \"\" MINT FACE 790.00 3 0 | Название товара: укажите значение",
            "product-add CLN-01 Гель MINT FACE abc 3 0 | Введите цену числом",
            "product-add CLN-01 Гель MINT FACE 790.00 99999999999 0 | целое число в допустимом диапазоне"
    })
    void recoversFromInvalidInputAndExitsOnEof(String input, String error) {
        String output = runConsole(input + "\nproduct-list\n");

        assertTrue(output.contains(error));
        assertTrue(output.contains("Каталог пуст."));
        assertFalse(output.contains("До свидания!"));
    }

    @Test
    void acceptsAnEmptyInputStream() {
        assertTrue(runConsole("").contains("Магазин косметики."));
    }

    private String runConsole(String commands) {
        StringWriter transcript = new StringWriter();
        PrintWriter output = new PrintWriter(transcript, true);
        InMemoryProductRepository products = new InMemoryProductRepository();
        CategoryService categories = new CategoryService(new InMemoryCategoryRepository(), products);
        BrandService brands = new BrandService(new InMemoryBrandRepository(), products);
        StockMovementService movements = new StockMovementService(new InMemoryStockMovementRepository());
        DefaultCatalogService catalog = new DefaultCatalogService(products, categories, brands, movements);
        List<Command> handlers = CommandFactory.create(catalog, categories, brands, movements, output);
        try (Scanner input = new Scanner(commands)) {
            new ConsoleUI(input, output, handlers).start();
        }
        return transcript.toString();
    }
}
