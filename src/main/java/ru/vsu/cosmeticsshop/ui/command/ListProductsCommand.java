package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.ui.ProductPrinter;

import java.util.List;

final class ListProductsCommand implements Command {
    private final CatalogService service;
    private final ProductPrinter printer;

    ListProductsCommand(CatalogService service, ProductPrinter printer) {
        this.service = service;
        this.printer = printer;
    }

    @Override
    public String key() {
        return "product-list";
    }

    @Override
    public String usage() {
        return key();
    }

    @Override
    public int argumentCount() {
        return 0;
    }

    @Override
    public CommandResult execute(List<String> arguments) {
        printer.printList(service.list(), "Каталог пуст.");
        return CommandResult.CONTINUE;
    }
}
