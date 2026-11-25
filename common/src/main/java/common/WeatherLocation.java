package common;

public record WeatherLocation(
        String name,
        String region,
        String country,
        Double latitude,
        Double longitude) {}
