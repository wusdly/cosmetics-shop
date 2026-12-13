package ru.vsu.cosmeticsshop.ui.command;

import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.StockMovementService;
import ru.vsu.cosmeticsshop.ui.ProductPrinter;

import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

public final class CommandFactory {
    private static final List<String> CODE = List.of("<код>");
    private static final List<String> CODE_AND_NAME = List.of("<код>", "\"<название>\"");

    private CommandFactory() {
    }

    public static List<Command> create(
            CatalogService service, CategoryService categories, BrandService brands,
            StockMovementService movements, PrintWriter output
    ) {
        CatalogCommandActions actions = new CatalogCommandActions(categories, brands, movements, output);
        List<Command> commands = new ArrayList<>();
        commands.addAll(productCommands(service, output));
        commands.addAll(categoryCommands(actions));
        commands.addAll(brandCommands(actions));
        commands.add(new ActionCommand("stock-history", actions::printHistory));
        commands.add(new ExitCommand(output));
        commands.add(new HelpCommand(commands, output));
        return List.copyOf(commands);
    }

    private static List<Command> productCommands(CatalogService service, PrintWriter output) {
        ProductPrinter printer = new ProductPrinter(output, service);
        return List.of(
                new AddProductCommand(service, output),
                new ListProductsCommand(service, printer),
                new GetProductCommand(service, printer),
                new SellProductCommand(service, printer),
                new RestockProductCommand(service, printer),
                new ListOutOfStockCommand(service, printer),
                new ActionCommand("product-at-minimum",
                        () -> printer.printList(service.listAtMinimumStock(), "Нет товаров на минимуме или ниже.")),
                new DeleteProductCommand(service, output)
        );
    }

    private static List<Command> categoryCommands(CatalogCommandActions actions) {
        return List.of(
                new ActionCommand("category-add", CODE_AND_NAME, actions::addCategory),
                new ActionCommand("category-get", CODE, actions::getCategory),
                new ActionCommand("category-list", actions::listCategories),
                new ActionCommand("category-delete", CODE, actions::deleteCategory)
        );
    }

    private static List<Command> brandCommands(CatalogCommandActions actions) {
        return List.of(
                new ActionCommand("brand-add", CODE_AND_NAME, actions::addBrand),
                new ActionCommand("brand-get", CODE, actions::getBrand),
                new ActionCommand("brand-list", actions::listBrands),
                new ActionCommand("brand-delete", CODE, actions::deleteBrand)
        );
    }
}
