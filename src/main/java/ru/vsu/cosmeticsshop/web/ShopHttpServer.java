package ru.vsu.cosmeticsshop.web;

import org.apache.catalina.Context;
import org.apache.catalina.LifecycleException;
import org.apache.catalina.connector.Connector;
import org.apache.catalina.startup.Tomcat;
import ru.vsu.cosmeticsshop.service.BrandService;
import ru.vsu.cosmeticsshop.service.CatalogService;
import ru.vsu.cosmeticsshop.service.CategoryService;
import ru.vsu.cosmeticsshop.service.StockMovementService;

import java.io.IOException;

public final class ShopHttpServer implements AutoCloseable {
    private static final String HOST = "127.0.0.1";
    private final Tomcat tomcat = new Tomcat();

    public ShopHttpServer(int port, CatalogService products, BrandService brands, CategoryService categories,
                          StockMovementService movements) {
        tomcat.setBaseDir("build/tomcat");
        tomcat.setPort(port);
        Connector connector = tomcat.getConnector();
        connector.setProperty("address", HOST);
        connector.setEncodedSolidusHandling("passthrough");
        connector.setThrowOnFailure(true);

        Context context = tomcat.addContext("", null);
        Tomcat.addServlet(context, "api", new ShopApi(products, brands, categories, movements));
        context.addServletMapping("/api/*", "api");
        Tomcat.addServlet(context, "static", new StaticFilesServlet());
        context.addServletMapping("/", "static");
    }

    public void start() throws IOException {
        try {
            tomcat.start();
        } catch (LifecycleException exception) {
            throw new IOException("Не удалось запустить Tomcat. Проверьте доступность порта.", exception);
        }
    }

    public int port() {
        return tomcat.getConnector().getLocalPort();
    }

    public void await() {
        tomcat.getServer().await();
    }

    @Override
    public void close() {
        try {
            try {
                tomcat.stop();
            } finally {
                tomcat.destroy();
            }
        } catch (LifecycleException exception) {
            throw new IllegalStateException("Не удалось остановить Tomcat.", exception);
        }
    }
}
