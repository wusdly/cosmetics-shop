package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.service.CatalogService;

import java.io.PrintWriter;
import java.util.List;

final class DeleteProductCommand implements Command {
    private final CatalogService service;
    private final PrintWriter output;

    DeleteProductCommand(CatalogService service, PrintWriter output) {
        this.service = service;
        this.output = output;
    }

    @Override
    public String key() {
        return "product-delete";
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
        service.delete(arguments.getFirst());
        output.println("Товар удалён.");
        return CommandResult.CONTINUE;
    }
}
