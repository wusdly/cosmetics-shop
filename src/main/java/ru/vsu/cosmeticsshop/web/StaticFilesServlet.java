package ru.vsu.cosmeticsshop.web;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class StaticFilesServlet extends HttpServlet {
    @Override
    protected void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!"GET".equals(request.getMethod())) {
            response.setHeader("Allow", "GET");
            response.setStatus(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        super.service(request, response);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getRequestURI();
        switch (path) {
            case "/" -> {
                path = "/index.html";
                response.setContentType("text/html");
            }
            case "/styles.css" -> response.setContentType("text/css");
            case "/app.js" -> response.setContentType("text/javascript");
            default -> {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
        }
        try (var resource = getClass().getResourceAsStream("/web" + path)) {
            if (resource == null) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            resource.transferTo(response.getOutputStream());
        }
    }
}
