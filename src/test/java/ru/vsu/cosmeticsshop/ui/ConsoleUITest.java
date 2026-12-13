package ru.vsu.cosmeticsshop.ui;

import org.junit.jupiter.api.Test;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.ui.command.CommandFactory;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Scanner;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleUITest {
    @Test
    void runsCatalogCommandsWithQuotedArgumentsAndStopsAfterExit() {
        String output = runConsole("""
                help
                product-add CLN-01 "Гель для умывания" "Мята и ромашка" 790.00 3
                product-list
                product-get cln-01
                product-sell CLN-01 3
                product-out-of-stock
                product-restock CLN-01 5
                product-out-of-stock
                product-delete CLN-01
                product-get CLN-01
                exit
                unexpected-command
                """);

        assertTrue(output.contains("product-out-of-stock"));
        assertTrue(output.contains("CLN-01 | Гель для умывания | Мята и ромашка"));
        assertTrue(output.contains("Название: Гель для умывания"));
        assertTrue(output.contains("Остаток CLN-01: 0 шт."));
        assertTrue(output.contains("0 шт. (нет в наличии)"));
        assertTrue(output.contains("Остаток CLN-01: 5 шт."));
        assertTrue(output.contains("Нет товаров с нулевым остатком."));
        assertTrue(output.contains("Товар удалён."));
        assertTrue(output.contains("Товар с артикулом CLN-01 не найден."));
        assertTrue(output.contains("До свидания!"));
        assertFalse(output.contains("Неизвестная команда"));
    }

    @Test
    void recoversFromInvalidInputAndEndsAtEof() {
        String output = runConsole("""

                unknown
                product-get
                product-list extra
                product-add CLN-01 "Гель
                product-add CLN-01 "Гель"extra Мята 790.00 3
                product-add CLN-01 "" Мята 790.00 3
                product-add CLN-01 Гель Мята abc 3
                product-add CLN-01 Гель Мята 790.00 99999999999
                product-list
                """);

        assertTrue(output.contains("Неизвестная команда"));
        assertTrue(output.contains("Формат команды: product-get <артикул>"));
        assertTrue(output.contains("Формат команды: product-list"));
        assertTrue(output.contains("Закройте кавычки"));
        assertTrue(output.contains("После закрывающей кавычки нужен пробел"));
        assertTrue(output.contains("Укажите название и бренд"));
        assertTrue(output.contains("Введите цену числом"));
        assertTrue(output.contains("целое число в допустимом диапазоне"));
        assertTrue(output.contains("Каталог пуст."));
    }

    private String runConsole(String commands) {
        StringWriter transcript = new StringWriter();
        PrintWriter output = new PrintWriter(transcript, true);
        CatalogService service = new DefaultCatalogService(new InMemoryProductRepository());
        try (Scanner input = new Scanner(commands)) {
            new ConsoleUI(input, output, CommandFactory.create(service, output)).start();
        }
        return transcript.toString();
    }
}
