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
    private CommandFactory() {
    }

    public static List<Command> create(
            CatalogService service, CategoryService categories, BrandService brands,
            StockMovementService movements, PrintWriter output
    ) {
        ProductPrinter printer = new ProductPrinter(output);
        CatalogCommandActions actions = new CatalogCommandActions(categories, brands, movements, output);
        List<String> code = List.of("<код>");
        List<String> codeAndName = List.of("<код>", "\"<название>\"");
        List<Command> commands = new ArrayList<>(List.of(
                new AddProductCommand(service, output),
                new ListProductsCommand(service, printer),
                new GetProductCommand(service, printer),
                new SellProductCommand(service, printer),
                new RestockProductCommand(service, printer),
                new ListOutOfStockCommand(service, printer),
                new ActionCommand("product-at-minimum",
                        () -> printer.printList(service.listAtMinimumStock(), "Нет товаров на минимуме или ниже.")),
                new DeleteProductCommand(service, output),
                new ActionCommand("category-add", codeAndName, actions::addCategory),
                new ActionCommand("category-get", code, actions::getCategory),
                new ActionCommand("category-list", actions::listCategories),
                new ActionCommand("category-delete", code, actions::deleteCategory),
                new ActionCommand("brand-add", codeAndName, actions::addBrand),
                new ActionCommand("brand-get", code, actions::getBrand),
                new ActionCommand("brand-list", actions::listBrands),
                new ActionCommand("brand-delete", code, actions::deleteBrand),
                new ActionCommand("stock-history", actions::printHistory),
                new ExitCommand(output)
        ));
        commands.add(new HelpCommand(commands, output));
        return List.copyOf(commands);
    }
}
