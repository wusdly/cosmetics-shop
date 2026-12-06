package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.ui.ProductPrinter;

import java.util.List;

final class GetProductCommand implements Command {
    private final CatalogService service;
    private final ProductPrinter printer;

    GetProductCommand(CatalogService service, ProductPrinter printer) {
        this.service = service;
        this.printer = printer;
    }

    @Override
    public String key() {
        return "product-get";
    }

    @Override
    public String usage() {
        return key() + " <артикул>";
    }

    @Override
    public int argumentCount() {
        return 1;
    }

    @Override
    public CommandResult execute(List<String> arguments) {
        printer.printCard(service.get(arguments.getFirst()));
        return CommandResult.CONTINUE;
    }
}
