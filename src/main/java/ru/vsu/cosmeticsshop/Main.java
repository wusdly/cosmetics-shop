package ru.vsu.cosmeticsshop;

import ru.vsu.cosmeticsshop.exception.AppException;
import ru.vsu.cosmeticsshop.repository.ProductRepository;
import ru.vsu.cosmeticsshop.repository.jdbc.JdbcBrandRepository;
import ru.vsu.cosmeticsshop.repository.jdbc.JdbcCategoryRepository;
import ru.vsu.cosmeticsshop.repository.jdbc.JdbcDatabase;
import ru.vsu.cosmeticsshop.repository.jdbc.JdbcProductRepository;
import ru.vsu.cosmeticsshop.repository.jdbc.JdbcStockMovementRepository;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.service.StockMovementService;
import ru.vsu.cosmeticsshop.ui.ConsoleUI;
import ru.vsu.cosmeticsshop.ui.command.CommandFactory;
import ru.vsu.cosmeticsshop.web.ShopHttpServer;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class Main {
    private static final int WEB_PORT = 8080;

    public static void main(String[] args) {
        try {
            run(args);
        } catch (AppException | IOException exception) {
            PrintWriter errors = new PrintWriter(System.err, true, StandardCharsets.UTF_8);
            errors.println("Ошибка: " + exception.getMessage());
            System.exit(1);
        }
    }

    private static void run(String[] args) throws IOException {
        JdbcDatabase database = JdbcDatabase.fromEnvironment();
        database.verifyConnection();
        ProductRepository products = new JdbcProductRepository(database);
        CategoryService categories = new CategoryService(new JdbcCategoryRepository(database), products);
        BrandService brands = new BrandService(new JdbcBrandRepository(database), products);
        StockMovementService movements = new StockMovementService(new JdbcStockMovementRepository(database));
        CatalogService service = new DefaultCatalogService(products, categories, brands, movements, database);
        PrintWriter output = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        if (args.length == 1 && "--web".equals(args[0])) {
            ShopHttpServer server = new ShopHttpServer(WEB_PORT, service, brands, categories, movements);
            Runtime.getRuntime().addShutdownHook(new Thread(server::close));
            server.start();
            output.println("http://127.0.0.1:" + server.port());
            server.await();
            return;
        }
        try (Scanner input = new Scanner(System.in, StandardCharsets.UTF_8)) {
            ConsoleUI console = new ConsoleUI(
                    input, output, CommandFactory.create(service, categories, brands, movements, output)
            );
            console.start();
        }
    }
}
