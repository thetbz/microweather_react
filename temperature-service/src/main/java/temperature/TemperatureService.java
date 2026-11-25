package temperature;

import common.OpenMeteoClient;
import common.WeatherLocation;
import common.WeatherServiceSupport;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TemperatureService {
    private TemperatureService() {}

    public static void main(String[] args) throws IOException {
        WeatherServiceSupport.start("Temperature service", 8081, "/temperature", TemperatureService::getTemperature);
    }

    private static Map<String, Object> getTemperature(WeatherLocation location) throws Exception {
        Map<String, Object> forecast = OpenMeteoClient.forecast(location,
                "temperature_2m,apparent_temperature,relative_humidity_2m,weather_code",
                "weather_code,temperature_2m_max,temperature_2m_min");
        Map<?, ?> currentData = OpenMeteoClient.map(forecast.get("current"));
        Map<?, ?> dailyData = OpenMeteoClient.map(forecast.get("daily"));

        Map<String, Object> current = new LinkedHashMap<>();
        current.put("temperature", currentData.get("temperature_2m"));
        current.put("feelsLike", currentData.get("apparent_temperature"));
        current.put("humidity", currentData.get("relative_humidity_2m"));
        current.put("weatherCode", currentData.get("weather_code"));
        current.put("description", OpenMeteoClient.description(currentData.get("weather_code")));

        List<?> dates = OpenMeteoClient.list(dailyData.get("time"));
        List<?> highs = OpenMeteoClient.list(dailyData.get("temperature_2m_max"));
        List<?> lows = OpenMeteoClient.list(dailyData.get("temperature_2m_min"));
        List<?> codes = OpenMeteoClient.list(dailyData.get("weather_code"));
        List<Map<String, Object>> days = new ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            Map<String, Object> day = new LinkedHashMap<>();
            Object code = OpenMeteoClient.at(codes, i);
            day.put("date", dates.get(i));
            day.put("high", OpenMeteoClient.at(highs, i));
            day.put("low", OpenMeteoClient.at(lows, i));
            day.put("description", OpenMeteoClient.description(code));
            days.add(day);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("location", forecast.get("location"));
        result.put("timezone", forecast.get("timezone"));
        result.put("current", current);
        result.put("daily", days);
        return result;
    }
}
