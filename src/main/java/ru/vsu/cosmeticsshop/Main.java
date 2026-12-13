package ru.vsu.cosmeticsshop;

import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryBrandRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryCategoryRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryStockMovementRepository;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.service.StockMovementService;
import ru.vsu.cosmeticsshop.ui.ConsoleUI;
import ru.vsu.cosmeticsshop.ui.command.CommandFactory;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        InMemoryProductRepository products = new InMemoryProductRepository();
        CategoryService categories = new CategoryService(new InMemoryCategoryRepository(), products);
        BrandService brands = new BrandService(new InMemoryBrandRepository(), products);
        StockMovementService movements = new StockMovementService(new InMemoryStockMovementRepository());
        CatalogService service = new DefaultCatalogService(products, categories, brands, movements);
        PrintWriter output = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        try (Scanner input = new Scanner(System.in, StandardCharsets.UTF_8)) {
            ConsoleUI console = new ConsoleUI(
                    input, output, CommandFactory.create(service, categories, brands, movements, output)
            );
            console.start();
        }
    }
}
