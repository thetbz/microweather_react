package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.Executors;

public final class WebService {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/health", exchange -> send(exchange, 200, "application/json; charset=utf-8", "{\"status\":\"ok\"}"));
        server.createContext("/api/locations", WebService::locations);
        server.createContext("/api/temperature", exchange -> proxy(exchange, 8081, "/temperature"));
        server.createContext("/api/precipitation", exchange -> proxy(exchange, 8082, "/precipitation"));
        server.createContext("/api/wind", exchange -> proxy(exchange, 8083, "/wind"));
        server.createContext("/", WebService::staticResource);
        server.start();
        System.out.println("Web service escuchando en http://localhost:8080");
    }

    private static void staticResource(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            send(exchange, 405, "text/plain; charset=utf-8", "Método no permitido.");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        if (path.contains("..") || path.contains("\\")) {
            send(exchange, 400, "text/plain; charset=utf-8", "Ruta no válida.");
            return;
        }

        try (var resource = WebService.class.getResourceAsStream(path)) {
            if (resource == null) {
                send(exchange, 404, "text/plain; charset=utf-8", "No se encontró el recurso solicitado.");
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", contentType(path));
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            byte[] bytes = resource.readAllBytes();
            exchange.sendResponseHeaders(200, bytes.length);
            try (var output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
    }

    private static String contentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=utf-8";
        if (path.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (path.endsWith(".css")) return "text/css; charset=utf-8";
        if (path.endsWith(".svg")) return "image/svg+xml";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".ico")) return "image/x-icon";
        return "application/octet-stream";
    }

    private static void proxy(HttpExchange exchange, int port, String path) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            send(exchange, 405, "application/json; charset=utf-8", "{\"error\":\"Método no permitido.\"}");
            return;
        }
        String city = queryParam(exchange.getRequestURI().getRawQuery(), "city");
        if (city == null || city.isBlank() || city.length() > 100) {
            send(exchange, 400, "application/json; charset=utf-8", "{\"error\":\"Introduce una ciudad válida.\"}");
            return;
        }
        try {
            String rawQuery = exchange.getRequestURI().getRawQuery();
            StringBuilder url = new StringBuilder("http://localhost:")
                    .append(port).append(path).append("?city=")
                    .append(URLEncoder.encode(city, StandardCharsets.UTF_8));
            for (String parameter : new String[] {"latitude", "longitude", "region", "country"}) {
                String value = queryParam(rawQuery, parameter);
                if (value != null) {
                    url.append('&').append(parameter).append('=')
                            .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
                }
            }
            HttpRequest request = HttpRequest.newBuilder(URI.create(url.toString()))
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build();
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            send(exchange, response.statusCode(), "application/json; charset=utf-8", response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            send(exchange, 502, "application/json; charset=utf-8", "{\"error\":\"La consulta fue interrumpida.\"}");
        } catch (IOException e) {
            System.err.println("No se pudo contactar con el servicio del puerto " + port + ": " + e.getMessage());
            send(exchange, 502, "application/json; charset=utf-8", "{\"error\":\"El servicio meteorológico no está disponible.\"}");
        }
    }

    private static void locations(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            send(exchange, 405, "application/json; charset=utf-8", "{\"error\":\"Método no permitido.\"}");
            return;
        }

        String query = queryParam(exchange.getRequestURI().getRawQuery(), "name");
        if (query == null || query.trim().length() < 2 || query.length() > 100) {
            send(exchange, 400, "application/json; charset=utf-8", "{\"error\":\"Escribe al menos dos letras.\"}");
            return;
        }

        try {
            String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                    + URLEncoder.encode(query.trim(), StandardCharsets.UTF_8)
                    + "&count=6&language=es&format=json";
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            send(exchange, response.statusCode(), "application/json; charset=utf-8", response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            send(exchange, 502, "application/json; charset=utf-8", "{\"error\":\"La búsqueda fue interrumpida.\"}");
        } catch (IOException e) {
            System.err.println("No se pudo consultar el servicio de geocodificación: " + e.getMessage());
            send(exchange, 502, "application/json; charset=utf-8", "{\"error\":\"No se pudieron cargar las sugerencias.\"}");
        }
    }

    private static String queryParam(String rawQuery, String key) {
        if (rawQuery == null) return null;
        for (String part : rawQuery.split("&")) {
            String[] pair = part.split("=", 2);
            if (pair.length == 2 && pair[0].equals(key)) {
                return java.net.URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
