package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.service.CatalogService;

import java.io.PrintWriter;
import java.math.BigDecimal;
import java.util.List;

final class AddProductCommand implements Command {
    private static final int EXPECTED_ARGUMENT_COUNT = 5;

    private final CatalogService service;
    private final PrintWriter output;

    AddProductCommand(CatalogService service, PrintWriter output) {
        this.service = service;
        this.output = output;
    }

    @Override
    public String key() {
        return "product-add";
    }

    @Override
    public String usage() {
        return key() + " <артикул> \"<название>\" \"<бренд>\" <цена> <остаток>";
    }

    @Override
    public int argumentCount() {
        return EXPECTED_ARGUMENT_COUNT;
    }

    @Override
    public CommandResult execute(List<String> arguments) {
        String sku = arguments.get(0);
        String name = arguments.get(1);
        String brand = arguments.get(2);
        BigDecimal price = CommandArguments.price(arguments.get(3));
        int stock = CommandArguments.integer(arguments.get(4), "Остаток");
        Product product = service.add(new Product(sku, name, brand, price, stock));
        output.println("Добавлен товар " + product.sku() + ": " + product.name());
        return CommandResult.CONTINUE;
    }
}
