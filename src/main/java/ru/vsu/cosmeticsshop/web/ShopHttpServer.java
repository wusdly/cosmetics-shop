package ru.vsu.cosmeticsshop.web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.StockMovementService;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ShopHttpServer implements AutoCloseable {
    private final HttpServer server;
    private final ExecutorService executor;

    public ShopHttpServer(int port, CatalogService products, BrandService brands, CategoryService categories,
                          StockMovementService movements) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        executor = Executors.newSingleThreadExecutor();
        server.setExecutor(executor);
        server.createContext("/api", new ShopApi(products, brands, categories, movements));
        server.createContext("/", ShopHttpServer::servePage);
    }

    public void start() {
        server.start();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdown();
    }

    private static void servePage(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
                exchange.sendResponseHeaders(HttpURLConnection.HTTP_BAD_METHOD, -1);
                return;
            }
            String path = exchange.getRequestURI().getPath();
            String file = switch (path) {
                case "/" -> "index.html";
                case "/styles.css", "/app.js" -> path.substring(1);
                default -> "";
            };
            if (file.isEmpty()) {
                exchange.sendResponseHeaders(HttpURLConnection.HTTP_NOT_FOUND, -1);
                return;
            }
            try (var resource = ShopHttpServer.class.getResourceAsStream("/web/" + file)) {
                if (resource == null) {
                    exchange.sendResponseHeaders(HttpURLConnection.HTTP_NOT_FOUND, -1);
                    return;
                }
                String type = switch (file) {
                    case "styles.css" -> "text/css";
                    case "app.js" -> "text/javascript";
                    default -> "text/html";
                };
                byte[] body = resource.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
                exchange.sendResponseHeaders(HttpURLConnection.HTTP_OK, body.length);
                exchange.getResponseBody().write(body);
            }
        }
    }
}
