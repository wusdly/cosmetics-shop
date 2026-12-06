package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.ui.ProductPrinter;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public final class CommandFactory {
    private CommandFactory() {
    }

    public static List<Command> create(CatalogService service, PrintWriter output) {
        ProductPrinter printer = new ProductPrinter(output);
        List<Command> commands = new ArrayList<>(List.of(
                new AddProductCommand(service, output),
                new ListProductsCommand(service, printer),
                new GetProductCommand(service, printer),
                new SellProductCommand(service, printer),
                new RestockProductCommand(service, printer),
                new ListOutOfStockCommand(service, printer),
                new DeleteProductCommand(service, output),
                new ExitCommand(output)
        ));
        commands.add(new HelpCommand(commands, output));
        return List.copyOf(commands);
    }
}
