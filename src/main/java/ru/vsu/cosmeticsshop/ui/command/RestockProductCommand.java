package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.ui.ProductPrinter;

import java.util.List;

final class RestockProductCommand implements Command {
    private static final int EXPECTED_ARGUMENT_COUNT = 2;

    private final CatalogService service;
    private final ProductPrinter printer;

    RestockProductCommand(CatalogService service, ProductPrinter printer) {
        this.service = service;
        this.printer = printer;
    }

    @Override
    public String key() {
        return "product-restock";
    }

    @Override
    public String usage() {
        return key() + " <артикул> <количество>";
    }

    @Override
    public int argumentCount() {
        return EXPECTED_ARGUMENT_COUNT;
    }

    @Override
    public CommandResult execute(List<String> arguments) {
        String sku = arguments.getFirst();
        int quantity = CommandArguments.integer(arguments.getLast(), "Количество");
        printer.printStock(service.restock(sku, quantity));
        return CommandResult.CONTINUE;
    }
}
