package ru.vsu.cosmeticsshop.web;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryBrandRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryCategoryRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryProductRepository;
import ru.vsu.cosmeticsshop.repository.inmemory.InMemoryStockMovementRepository;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.DefaultCatalogService;
import ru.vsu.cosmeticsshop.service.StockMovementService;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopApiTest {
    private static final String HOST = "127.0.0.1";
    private static final String PRODUCT = "products/gel";
    private static final String SALE = PRODUCT + "/sales";
    private static final String QUANTITY = "{\"quantity\":2}";

    private final HttpClient client = HttpClient.newHttpClient();
    private ShopHttpServer server;

    @BeforeEach
    void start() throws Exception {
        var products = new InMemoryProductRepository();
        var brands = new BrandService(new InMemoryBrandRepository(), products);
        var categories = new CategoryService(new InMemoryCategoryRepository(), products);
        var movements = new StockMovementService(new InMemoryStockMovementRepository());
        brands.add("brand", "Бренд");
        categories.add("care", "Уход");
        var catalog = new DefaultCatalogService(products, categories, brands, movements);
        server = new ShopHttpServer(0, catalog, brands, categories, movements);
        server.start();
    }

    @AfterEach
    void stop() {
        client.close();
        if (server != null) {
            server.close();
        }
    }

    @ParameterizedTest
    @CsvSource({"/,text/html", "/styles.css,text/css", "/app.js,text/javascript"})
    void servesFrontendResources(String path, String contentType) throws Exception {
        var request = HttpRequest.newBuilder(uri(path)).GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertTrue(response.headers().firstValue("Content-Type").orElseThrow().startsWith(contentType));
        assertFalse(response.body().isBlank());
    }

    @Test
    void preservesEncodedSlashAndPlusInIdentifiers() throws Exception {
        String json = "{\"id\":\"a/b+c\",\"name\":\"Бренд\"}";
        assertEquals(201, send("POST", "brands", json).statusCode());
        String path = "brands/a%2Fb%2Bc";
        var found = send("GET", path, null);
        assertEquals(200, found.statusCode());
        assertEquals("A/B+C", Json.read(found.body()).get("id"));
        assertEquals(200, send("DELETE", path, null).statusCode());
    }

    @Test
    void releasesPortOnShutdown() throws Exception {
        int port = server.port();
        server.close();
        server = null;
        try (ServerSocket socket = new ServerSocket()) {
            socket.bind(new InetSocketAddress(HOST, port));
            assertTrue(socket.isBound());
        }
    }

    @Test
    void acceptsJsonAndPreservesHistoryAfterArchiving() throws Exception {
        createProduct();
        assertEquals(201, send("POST", SALE, QUANTITY).statusCode());
        var archived = send("DELETE", PRODUCT, null);
        assertEquals(200, archived.statusCode());
        assertTrue(archived.body().contains("\"archived\":true"));
        assertEquals(404, send("GET", PRODUCT, null).statusCode());
        assertTrue(send("GET", "stock-movements", null).body().contains("SALE"));
    }

    @Test
    void rejectsMalformedInputAndUnsupportedMethods() throws Exception {
        assertEquals(400, send("POST", "products", "{\"sku\":\"gel\",}").statusCode());
        var unsupported = send("PUT", "products", null);
        assertEquals(405, unsupported.statusCode());
        assertEquals("GET, POST", unsupported.headers().firstValue("Allow").orElseThrow());
        assertEquals(404, send("GET", "unknown", null).statusCode());
    }

    @Test
    void handlesTwoConcurrentSaleRequestsWithoutOverselling() throws Exception {
        createProduct();
        var first = client.sendAsync(request("POST", SALE, QUANTITY), HttpResponse.BodyHandlers.ofString());
        var second = client.sendAsync(request("POST", SALE, QUANTITY), HttpResponse.BodyHandlers.ofString());
        assertEquals(List.of(201, 409), List.of(first.get().statusCode(), second.get().statusCode())
                .stream().sorted().toList());
        assertTrue(send("GET", PRODUCT, null).body().contains("\"availableForSale\":0"));
    }

    @Test
    void checksDirectoriesFiltersAndRestock() throws Exception {
        for (String resource : List.of("brands", "categories")) {
            String id = resource.equals("brands") ? "brand" : "care";
            assertEquals(200, send("GET", resource, null).statusCode());
            assertEquals(200, send("GET", resource + "/" + id, null).statusCode());
            assertEquals(404, send("GET", resource + "/missing", null).statusCode());
            String json = "{\"id\":\"new\",\"name\":\"Новая запись\"}";
            assertEquals(201, send("POST", resource, json).statusCode());
            assertEquals(409, send("POST", resource, json).statusCode());
            assertEquals(200, send("DELETE", resource + "/new", null).statusCode());
        }
        createProduct();
        assertEquals(409, send("DELETE", "brands/brand", null).statusCode());
        assertEquals(409, send("DELETE", "categories/care", null).statusCode());
        assertEquals("[]", send("GET", "products?filter=out-of-stock", null).body());
        assertEquals(400, send("GET", "products?filter=unknown", null).statusCode());
        assertEquals(201, send("POST", SALE, QUANTITY).statusCode());
        assertTrue(send("GET", "products?filter=at-minimum", null).body().contains("GEL"));
        assertEquals(400, send("POST", PRODUCT + "/restocks", "{\"quantity\":0}").statusCode());
        assertEquals(201, send("POST", PRODUCT + "/restocks", QUANTITY).statusCode());
        assertTrue(send("GET", "stock-movements", null).body().contains("RESTOCK"));
        assertEquals(415, send("POST", "products", null).statusCode());
        assertEquals(413, send("POST", "products", " ".repeat(20_000)).statusCode());
    }

    @Test
    void checksJsonEscapingAndInvalidInput() throws Exception {
        String json = "{\"id\":\"new\",\"name\":\"Крем \\\"А\\\" \\\\ \\uD83C\\uDF3F\"}";
        var created = send("POST", "brands", json);
        assertEquals(201, created.statusCode(), created.body());
        assertEquals("Крем \"А\" \\ 🌿", Json.read(created.body()).get("name"));
        for (String invalid : List.of(
                "{\"id\":\"a\",\"id\":\"b\"}", "{\"id\":\"\\q\"}", "{\"id\":\"\\uD800\"}",
                "{\"id\":01}", "{\"id\":1.}", "{\"id\":[]}", "\u2003{}", "{\"id\":\"a\nb\"}")) {
            assertEquals(400, send("POST", "brands", invalid).statusCode(), invalid);
        }
        byte[] malformed = {(byte) 0xC3, 0x28};
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.port() + "/api/brands"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(malformed))
                .build();
        assertEquals(400, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    void exposesArchiveForReadingWhileKeepingStockOperationsActiveOnly() throws Exception {
        createProduct();
        assertEquals(201, send("POST", SALE, QUANTITY).statusCode());
        assertEquals(200, send("DELETE", PRODUCT, null).statusCode());
        String activeProduct = """
                {"sku":"cream","name":"Крем","brandId":"brand","categoryId":"care",
                 "price":99.90,"stock":3,"minimumStock":1}
                """;
        assertEquals(201, send("POST", "products", activeProduct).statusCode());

        String active = send("GET", "products", null).body();
        assertTrue(active.contains("\"sku\":\"CREAM\""));
        assertFalse(active.contains("\"sku\":\"GEL\""));
        var archive = send("GET", "products?filter=archived", null);
        assertEquals(200, archive.statusCode());
        assertTrue(archive.body().contains("\"sku\":\"GEL\""));
        assertFalse(archive.body().contains("\"sku\":\"CREAM\""));
        var detail = send("GET", PRODUCT + "?includeArchived=true", null);
        assertEquals(200, detail.statusCode());
        assertTrue(detail.body().contains("\"archived\":true"));

        String history = send("GET", "stock-movements", null).body();
        assertTrue(history.contains("\"productSku\":\"GEL\""));
        assertEquals(404, send("POST", SALE, QUANTITY).statusCode());
        assertEquals(404, send("POST", PRODUCT + "/restocks", QUANTITY).statusCode());
        assertEquals(history, send("GET", "stock-movements", null).body());
        assertEquals(detail.body(), send("GET", PRODUCT + "?includeArchived=true", null).body());
        assertEquals(201, send("POST", "products/cream/restocks", QUANTITY).statusCode());
        assertEquals(201, send("POST", "products/cream/sales", QUANTITY).statusCode());
    }
    private void createProduct() throws Exception {
        var created = send("POST", "products", """
                {"sku":"gel","name":"Гель","brandId":"brand","categoryId":"care",
                 "price":99.90,"stock":3,"minimumStock":1}
                """);
        assertEquals(201, created.statusCode(), created.body());
        assertTrue(created.body().contains("\"availableForSale\":2"));
    }

    private HttpResponse<String> send(String method, String path, String json) throws Exception {
        return client.send(request(method, path, json), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest request(String method, String path, String json) {
        var builder = HttpRequest.newBuilder(uri("/api/" + path));
        if (json == null) {
            return builder.method(method, HttpRequest.BodyPublishers.noBody()).build();
        }
        return builder.header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(json)).build();
    }

    private URI uri(String path) {
        return URI.create("http://" + HOST + ":" + server.port() + path);
    }
}
