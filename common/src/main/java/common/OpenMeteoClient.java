package common;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OpenMeteoClient {
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private OpenMeteoClient() {}

    public static Map<String, Object> forecast(
            WeatherLocation location, String currentFields, String dailyFields) throws Exception {
        WeatherLocation resolvedLocation = location;
        if (location.latitude() == null) {
            String encodedCity = URLEncoder.encode(location.name(), StandardCharsets.UTF_8);
            Map<String, Object> geocoding = getJson(
                    "https://geocoding-api.open-meteo.com/v1/search?name=" + encodedCity
                            + "&count=1&language=es&format=json");
            List<?> results = list(geocoding.get("results"));
            if (results.isEmpty()) throw new CityNotFoundException();

            Map<?, ?> place = map(results.get(0));
            resolvedLocation = new WeatherLocation(
                    string(place.get("name"), location.name()),
                    string(place.get("admin1"), ""),
                    string(place.get("country"), ""),
                    number(place.get("latitude")),
                    number(place.get("longitude")));
        }

        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + resolvedLocation.latitude()
                + "&longitude=" + resolvedLocation.longitude()
                + "&current=" + currentFields
                + "&daily=" + dailyFields
                + "&timezone=auto&forecast_days=5";
        Map<String, Object> forecast = getJson(url);

        Map<String, Object> locationData = new LinkedHashMap<>();
        locationData.put("name", resolvedLocation.name());
        locationData.put("region", resolvedLocation.region());
        locationData.put("country", resolvedLocation.country());

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("location", locationData);
        result.put("timezone", forecast.get("timezone"));
        result.put("current", map(forecast.get("current")));
        result.put("daily", map(forecast.get("daily")));
        return result;
    }

    public static List<?> list(Object value) {
        return value instanceof List<?> list ? list : List.of();
    }

    public static Map<?, ?> map(Object value) {
        return value instanceof Map<?, ?> map ? map : Map.of();
    }

    public static Object at(List<?> values, int index) {
        return index < values.size() ? values.get(index) : null;
    }

    public static String description(Object code) {
        if (!(code instanceof Number number)) return "Sin datos";
        return switch (number.intValue()) {
            case 0 -> "Despejado";
            case 1 -> "Mayormente despejado";
            case 2 -> "Parcialmente nuboso";
            case 3 -> "Nublado";
            case 45, 48 -> "Niebla";
            case 51, 53, 55 -> "Llovizna";
            case 56, 57 -> "Llovizna helada";
            case 61, 63, 65 -> "Lluvia";
            case 66, 67 -> "Lluvia helada";
            case 71, 73, 75, 77 -> "Nieve";
            case 80, 81, 82 -> "Chubascos";
            case 85, 86 -> "Chubascos de nieve";
            case 95 -> "Tormenta";
            case 96, 99 -> "Tormenta con granizo";
            default -> "Variable";
        };
    }

    private static Map<String, Object> getJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Open-Meteo respondio con HTTP " + response.statusCode());
        }
        return Json.parseObject(response.body());
    }

    private static String string(Object value, String fallback) {
        return value instanceof String text ? text : fallback;
    }

    private static Double number(Object value) {
        return value instanceof Number number ? number.doubleValue() : null;
    }

    public static final class CityNotFoundException extends Exception {}
}
