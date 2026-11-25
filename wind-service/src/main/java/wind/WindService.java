package wind;

import common.OpenMeteoClient;
import common.WeatherLocation;
import common.WeatherServiceSupport;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class WindService {
    private WindService() {}

    public static void main(String[] args) throws IOException {
        WeatherServiceSupport.start("Wind service", 8083, "/wind", WindService::getWind);
    }

    private static Map<String, Object> getWind(WeatherLocation location) throws Exception {
        Map<String, Object> forecast = OpenMeteoClient.forecast(location,
                "wind_speed_10m,wind_direction_10m,wind_gusts_10m",
                "wind_speed_10m_max");
        Map<?, ?> currentData = OpenMeteoClient.map(forecast.get("current"));

        Map<String, Object> current = new LinkedHashMap<>();
        current.put("speed", currentData.get("wind_speed_10m"));
        current.put("direction", currentData.get("wind_direction_10m"));
        current.put("gusts", currentData.get("wind_gusts_10m"));

        Map<?, ?> dailyData = OpenMeteoClient.map(forecast.get("daily"));
        List<?> dates = OpenMeteoClient.list(dailyData.get("time"));
        List<?> speeds = OpenMeteoClient.list(dailyData.get("wind_speed_10m_max"));
        List<Map<String, Object>> days = new ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            Map<String, Object> day = new LinkedHashMap<>();
            day.put("date", dates.get(i));
            day.put("maxSpeed", OpenMeteoClient.at(speeds, i));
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
