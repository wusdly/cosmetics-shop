package ru.vsu.cosmeticsshop.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import ru.vsu.cosmeticsshop.domain.Product;
import ru.vsu.cosmeticsshop.exception.AppException;
import ru.vsu.cosmeticsshop.exception.DatabaseException;
import ru.vsu.cosmeticsshop.exception.ProductNotFoundException;
import ru.vsu.cosmeticsshop.exception.ValidationException;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.StockMovementService;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class ShopApi implements HttpHandler {
    private static final String INCLUDE_ARCHIVED = "includeArchived=true";
    private static final String JSON = "application/json";
    private static final String GET = "GET";
    private static final String POST = "POST";
    private static final String DELETE = "DELETE";
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final int MAX_BODY_BYTES = 16_384;
    private static final int UNSUPPORTED_MEDIA_TYPE = 415;

    private final CatalogService products;
    private final BrandService brands;
    private final CategoryService categories;
    private final StockMovementService movements;

    ShopApi(CatalogService products, BrandService brands, CategoryService categories, StockMovementService movements) {
        this.products = products;
        this.brands = brands;
        this.categories = categories;
        this.movements = movements;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            Response response;
            try {
                response = route(exchange);
            } catch (RequestException exception) {
                response = error(exception.status, exception.getMessage());
            } catch (ProductNotFoundException exception) {
                response = error(HttpURLConnection.HTTP_NOT_FOUND, exception.getMessage());
            } catch (IllegalArgumentException | ArithmeticException exception) {
                response = error(HttpURLConnection.HTTP_BAD_REQUEST, exception.getMessage());
            } catch (DatabaseException exception) {
                response = error(HttpURLConnection.HTTP_INTERNAL_ERROR, exception.getMessage());
            } catch (ValidationException exception) {
                int status = switch (exception.kind()) {
                    case INVALID_INPUT -> HttpURLConnection.HTTP_BAD_REQUEST;
                    case NOT_FOUND -> HttpURLConnection.HTTP_NOT_FOUND;
                    case CONFLICT -> HttpURLConnection.HTTP_CONFLICT;
                };
                response = error(status, exception.getMessage());
            } catch (AppException exception) {
                response = error(HttpURLConnection.HTTP_BAD_REQUEST, exception.getMessage());
            } catch (RuntimeException exception) {
                response = error(HttpURLConnection.HTTP_INTERNAL_ERROR, "Не удалось выполнить запрос.");
            }
            byte[] body = Json.write(response.body()).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", JSON + "; charset=utf-8");
            exchange.sendResponseHeaders(response.status(), body.length);
            exchange.getResponseBody().write(body);
        }
    }

    private Response route(HttpExchange exchange) throws IOException {
        String[] path = exchange.getRequestURI().getRawPath().split("/", -1);
        if (path.length < 3 || !path[1].equals("api")) {
            return notFound();
        }
        return switch (path[2]) {
            case "products" -> products(exchange, path);
            case "brands" -> directory(exchange, path,
                    () -> brands.list().stream().map(brand -> entry(brand.id(), brand.name())).toList(),
                    id -> { var brand = brands.get(id); return entry(brand.id(), brand.name()); },
                    fields -> { var brand = brands.add(string(fields, ID), string(fields, NAME));
                        return entry(brand.id(), brand.name()); }, brands::delete);
            case "categories" -> directory(exchange, path,
                    () -> categories.list().stream().map(category -> entry(category.id(), category.name())).toList(),
                    id -> { var category = categories.get(id); return entry(category.id(), category.name()); },
                    fields -> { var category = categories.add(string(fields, ID), string(fields, NAME));
                        return entry(category.id(), category.name()); }, categories::delete);
            case "stock-movements" -> history(exchange, path);
            default -> notFound();
        };
    }

    private Response products(HttpExchange exchange, String[] path) throws IOException {
        String method = exchange.getRequestMethod();
        if (path.length == 3) {
            if (GET.equals(method)) {
                String query = exchange.getRequestURI().getRawQuery();
                var result = switch (query == null ? "" : query) {
                    case "" -> products.list();
                    case "filter=out-of-stock" -> products.listOutOfStock();
                    case "filter=archived" -> products.listArchived();
                    case "filter=at-minimum" -> products.listAtMinimumStock();
                    default -> throw new IllegalArgumentException("Неизвестный фильтр.");
                };
                return ok(result.stream().map(this::product).toList());
            }
            if (POST.equals(method)) {
                var fields = read(exchange);
                return created(product(products.add(
                        string(fields, "sku"), string(fields, NAME), string(fields, "brandId"),
                        string(fields, "categoryId"), number(fields, "price"),
                        number(fields, "stock").intValueExact(), number(fields, "minimumStock").intValueExact())));
            }
            return methodNotAllowed(exchange, GET, POST);
        }
        String sku = decodeSegment(path[3]);
        if (path.length == 4 && !sku.isEmpty()) {
            return switch (method) {
                case GET -> ok(product(INCLUDE_ARCHIVED.equals(exchange.getRequestURI().getRawQuery())
                        ? products.getIncludingArchived(sku) : products.get(sku)));
                case DELETE -> {
                    Product deleted = products.delete(sku);
                    yield ok(Map.of("archived", deleted.archived(), "message", deleted.archived()
                            ? "Товар исключён из каталога, история операций сохранена." : "Товар удалён."));
                }
                default -> methodNotAllowed(exchange, GET, DELETE);
            };
        }
        if (path.length == 5 && !sku.isEmpty() && (path[4].equals("sales") || path[4].equals("restocks"))) {
            if (!POST.equals(method)) {
                return methodNotAllowed(exchange, POST);
            }
            int quantity = number(read(exchange), "quantity").intValueExact();
            Product updated = path[4].equals("sales") ? products.sell(sku, quantity) : products.restock(sku, quantity);
            return created(product(updated));
        }
        return notFound();
    }

    private Response directory(HttpExchange exchange, String[] path, Supplier<Object> list,
                               Function<String, Object> get, Function<Map<String, Object>, Object> add,
                               Consumer<String> delete) throws IOException {
        String method = exchange.getRequestMethod();
        if (path.length == 3) {
            return switch (method) {
                case GET -> ok(list.get());
                case POST -> created(add.apply(read(exchange)));
                default -> methodNotAllowed(exchange, GET, POST);
            };
        }
        if (path.length == 4 && !path[3].isEmpty()) {
            return switch (method) {
                case GET -> ok(get.apply(decodeSegment(path[3])));
                case DELETE -> {
                    delete.accept(decodeSegment(path[3]));
                    yield ok(Map.of("message", "Запись удалена."));
                }
                default -> methodNotAllowed(exchange, GET, DELETE);
            };
        }
        return notFound();
    }

    private Response history(HttpExchange exchange, String[] path) {
        if (path.length != 3) {
            return notFound();
        }
        if (!GET.equals(exchange.getRequestMethod())) {
            return methodNotAllowed(exchange, GET);
        }
        return ok(movements.list().stream().map(movement -> Map.of(
                ID, movement.id(), "productSku", movement.productSku(), "type", movement.type(),
                "quantity", movement.quantity(), "stockBefore", movement.stockBefore(),
                "stockAfter", movement.stockAfter(), "occurredAt", movement.occurredAt())).toList());
    }

    private Map<String, Object> product(Product product) {
        return Map.of("sku", product.sku(), NAME, product.name(), "brandId", product.brandId(),
                "categoryId", product.categoryId(), "price", product.price(), "stock", product.stock(),
                "minimumStock", product.minimumStock(), "archived", product.archived(),
                "availableForSale", product.archived() ? 0 : products.availableForSale(product));
    }

    private static Map<String, Object> entry(String id, String name) {
        return Map.of(ID, id, NAME, name);
    }

    private static Map<String, Object> read(HttpExchange exchange) throws IOException {
        String type = exchange.getRequestHeaders().getFirst("Content-Type");
        if (type == null || !JSON.equalsIgnoreCase(type.split(";", 2)[0].strip())) {
            throw new RequestException(UNSUPPORTED_MEDIA_TYPE, "Укажите Content-Type: application/json.");
        }
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            throw new RequestException(HttpURLConnection.HTTP_ENTITY_TOO_LARGE, "Слишком большой запрос.");
        }
        try {
            return Json.read(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString());
        } catch (CharacterCodingException exception) {
            throw new RequestException(HttpURLConnection.HTTP_BAD_REQUEST, "Тело запроса должно быть в UTF-8.");
        }
    }

    private static String decodeSegment(String segment) {
        return URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    private static String string(Map<String, Object> fields, String key) {
        if (fields.get(key) instanceof String value) {
            return value;
        }
        throw new IllegalArgumentException("Ожидается строка в поле " + key + ".");
    }

    private static BigDecimal number(Map<String, Object> fields, String key) {
        if (fields.get(key) instanceof BigDecimal value) {
            return value;
        }
        throw new IllegalArgumentException("Ожидается число в поле " + key + ".");
    }

    private static Response ok(Object body) {
        return new Response(HttpURLConnection.HTTP_OK, body);
    }

    private static Response created(Object body) {
        return new Response(HttpURLConnection.HTTP_CREATED, body);
    }

    private static Response notFound() {
        return error(HttpURLConnection.HTTP_NOT_FOUND, "Маршрут не найден.");
    }

    private static Response methodNotAllowed(HttpExchange exchange, String... allowed) {
        exchange.getResponseHeaders().set("Allow", String.join(", ", allowed));
        return error(HttpURLConnection.HTTP_BAD_METHOD, "Метод не поддерживается.");
    }

    private static Response error(int status, String message) {
        return new Response(status, Map.of("message", message));
    }

    private record Response(int status, Object body) {
    }

    private static final class RequestException extends RuntimeException {
        private final int status;

        RequestException(int status, String message) {
            super(message);
            this.status = status;
        }
    }
}
