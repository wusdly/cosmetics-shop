package ru.vsu.cosmeticsshop;

import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.ui.ConsoleUI;
import ru.vsu.cosmeticsshop.ui.command.CommandFactory;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        CatalogService service = new DefaultCatalogService(new InMemoryProductRepository());
        PrintWriter output = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        try (Scanner input = new Scanner(System.in, StandardCharsets.UTF_8)) {
            ConsoleUI console = new ConsoleUI(input, output, CommandFactory.create(service, output));
            console.start();
        }
    }
}
