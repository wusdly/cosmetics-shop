package ru.vsu.cosmeticsshop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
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
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

final class ShopApi extends HttpServlet {
    private static final String INCLUDE_ARCHIVED = "includeArchived=true";
    private static final String JSON = "application/json";
    private static final String GET = "GET";
    private static final String POST = "POST";
    private static final String DELETE = "DELETE";
    private static final String ID = "id";
    private static final String NAME = "name";
    private static final int MAX_BODY_BYTES = 16_384;
    private static final String PRODUCTS = "products";
    private static final String BRANDS = "brands";
    private static final String CATEGORIES = "categories";
    private static final String HISTORY = "stock-movements";
    private static final String SALES = "sales";
    private static final String RESTOCKS = "restocks";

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
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            List<String> allowed = allowedMethods(path(request));
            if (allowed.isEmpty()) {
                error(response, HttpServletResponse.SC_NOT_FOUND, "Маршрут не найден.");
            } else if (!allowed.contains(request.getMethod())) {
                response.setHeader("Allow", String.join(", ", allowed));
                error(response, HttpServletResponse.SC_METHOD_NOT_ALLOWED, "Метод не поддерживается.");
            } else {
                super.service(request, response);
            }
        } catch (RequestException exception) {
            error(response, exception.status, exception.getMessage());
        } catch (ProductNotFoundException exception) {
            error(response, HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
        } catch (IllegalArgumentException | ArithmeticException exception) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, exception.getMessage());
        } catch (DatabaseException exception) {
            error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, exception.getMessage());
        } catch (ValidationException exception) {
            int status = switch (exception.kind()) {
                case INVALID_INPUT -> HttpServletResponse.SC_BAD_REQUEST;
                case NOT_FOUND -> HttpServletResponse.SC_NOT_FOUND;
                case CONFLICT -> HttpServletResponse.SC_CONFLICT;
            };
            error(response, status, exception.getMessage());
        } catch (AppException exception) {
            error(response, HttpServletResponse.SC_BAD_REQUEST, exception.getMessage());
        } catch (RuntimeException exception) {
            error(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Не удалось выполнить запрос.");
        }
    }

    private static String[] path(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String prefix = request.getServletPath() + "/";
        return uri.startsWith(prefix) ? uri.substring(prefix.length()).split("/", -1) : new String[]{""};
    }

    private static List<String> allowedMethods(String[] path) {
        String resource = path[0];
        if (HISTORY.equals(resource) && path.length == 1) {
            return List.of(GET);
        }
        if (!PRODUCTS.equals(resource) && !BRANDS.equals(resource) && !CATEGORIES.equals(resource)) {
            return List.of();
        }
        if (path.length == 1) {
            return List.of(GET, POST);
        }
        if (path[1].isEmpty()) {
            return List.of();
        }
        if (path.length == 2) {
            return List.of(GET, DELETE);
        }
        if (PRODUCTS.equals(resource) && path.length == 3 && (SALES.equals(path[2]) || RESTOCKS.equals(path[2]))) {
            return List.of(POST);
        }
        return List.of();
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String[] path = path(request);
        Object result;
        synchronized (this) {
            result = path.length == 1
                    ? list(path[0], request.getQueryString())
                    : get(path[0], decodeSegment(path[1]), request.getQueryString());
        }
        write(response, HttpServletResponse.SC_OK, result);
    }

    private Object list(String resource, String query) {
        return switch (resource) {
            case BRANDS -> brands.list().stream().map(brand -> entry(brand.id(), brand.name())).toList();
            case CATEGORIES -> categories.list().stream()
                    .map(category -> entry(category.id(), category.name()))
                    .toList();
            case HISTORY -> history();
            case PRODUCTS -> {
                var result = switch (query == null ? "" : query) {
                    case "" -> products.list();
                    case "filter=out-of-stock" -> products.listOutOfStock();
                    case "filter=archived" -> products.listArchived();
                    case "filter=at-minimum" -> products.listAtMinimumStock();
                    default -> throw new IllegalArgumentException("Неизвестный фильтр.");
                };
                yield result.stream().map(this::product).toList();
            }
            default -> throw new IllegalArgumentException("Неизвестный раздел.");
        };
    }

    private Object get(String resource, String id, String query) {
        return switch (resource) {
            case BRANDS -> {
                var brand = brands.get(id);
                yield entry(brand.id(), brand.name());
            }
            case CATEGORIES -> {
                var category = categories.get(id);
                yield entry(category.id(), category.name());
            }
            case PRODUCTS -> product(INCLUDE_ARCHIVED.equals(query)
                    ? products.getIncludingArchived(id) : products.get(id));
            default -> throw new IllegalArgumentException("Неизвестный раздел.");
        };
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String[] path = path(request);
        var fields = read(request);
        Object result;
        synchronized (this) {
            result = switch (path[0]) {
                case BRANDS -> {
                    var brand = brands.add(string(fields, ID), string(fields, NAME));
                    yield entry(brand.id(), brand.name());
                }
                case CATEGORIES -> {
                    var category = categories.add(string(fields, ID), string(fields, NAME));
                    yield entry(category.id(), category.name());
                }
                case PRODUCTS -> product(changeProduct(path, fields));
                default -> throw new IllegalArgumentException("Неизвестный раздел.");
            };
        }
        write(response, HttpServletResponse.SC_CREATED, result);
    }

    private Product changeProduct(String[] path, Map<String, Object> fields) {
        if (path.length == 1) {
            return products.add(string(fields, "sku"), string(fields, NAME), string(fields, "brandId"),
                    string(fields, "categoryId"), number(fields, "price"),
                    number(fields, "stock").intValueExact(), number(fields, "minimumStock").intValueExact());
        }
        String sku = decodeSegment(path[1]);
        int quantity = number(fields, "quantity").intValueExact();
        return SALES.equals(path[2]) ? products.sell(sku, quantity) : products.restock(sku, quantity);
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String[] path = path(request);
        String id = decodeSegment(path[1]);
        Object result;
        synchronized (this) {
            if (PRODUCTS.equals(path[0])) {
                Product deleted = products.delete(id);
                result = Map.of("archived", deleted.archived(), "message", deleted.archived()
                        ? "Товар исключён из каталога, история операций сохранена." : "Товар удалён.");
            } else {
                if (BRANDS.equals(path[0])) {
                    brands.delete(id);
                } else {
                    categories.delete(id);
                }
                result = Map.of("message", "Запись удалена.");
            }
        }
        write(response, HttpServletResponse.SC_OK, result);
    }

    private Object history() {
        return movements.list().stream().map(movement -> Map.of(
                ID, movement.id(), "productSku", movement.productSku(), "type", movement.type(),
                "quantity", movement.quantity(), "stockBefore", movement.stockBefore(),
                "stockAfter", movement.stockAfter(), "occurredAt", movement.occurredAt())).toList();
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

    private static Map<String, Object> read(HttpServletRequest request) throws IOException {
        String type = request.getContentType();
        if (type == null || !JSON.equalsIgnoreCase(type.split(";", 2)[0].strip())) {
            throw new RequestException(HttpServletResponse.SC_UNSUPPORTED_MEDIA_TYPE,
                    "Укажите Content-Type: application/json.");
        }
        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            throw new RequestException(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
                    "Слишком большой запрос.");
        }
        try {
            return Json.read(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString());
        } catch (CharacterCodingException exception) {
            throw new RequestException(HttpServletResponse.SC_BAD_REQUEST,
                    "Тело запроса должно быть в UTF-8.");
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

    private static void write(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType(JSON);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(Json.write(body));
    }

    private static void error(HttpServletResponse response, int status, String message) throws IOException {
        write(response, status, Map.of("message", message));
    }

    private static final class RequestException extends RuntimeException {
        private final int status;

        RequestException(int status, String message) {
            super(message);
            this.status = status;
        }
    }
}
