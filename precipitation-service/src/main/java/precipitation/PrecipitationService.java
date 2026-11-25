package precipitation;

import common.OpenMeteoClient;
import common.WeatherLocation;
import common.WeatherServiceSupport;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PrecipitationService {
    private PrecipitationService() {}

    public static void main(String[] args) throws IOException {
        WeatherServiceSupport.start("Precipitation service", 8082, "/precipitation", PrecipitationService::getPrecipitation);
    }

    private static Map<String, Object> getPrecipitation(WeatherLocation location) throws Exception {
        Map<String, Object> forecast = OpenMeteoClient.forecast(location,
                "precipitation",
                "precipitation_sum,precipitation_probability_max");
        Map<?, ?> currentData = OpenMeteoClient.map(forecast.get("current"));
        Map<?, ?> dailyData = OpenMeteoClient.map(forecast.get("daily"));

        Map<String, Object> current = new LinkedHashMap<>();
        current.put("precipitation", currentData.get("precipitation"));
        List<?> dates = OpenMeteoClient.list(dailyData.get("time"));
        List<?> amounts = OpenMeteoClient.list(dailyData.get("precipitation_sum"));
        List<?> chances = OpenMeteoClient.list(dailyData.get("precipitation_probability_max"));
        List<Map<String, Object>> days = new ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            Map<String, Object> day = new LinkedHashMap<>();
            day.put("date", dates.get(i));
            day.put("amount", OpenMeteoClient.at(amounts, i));
            day.put("chance", OpenMeteoClient.at(chances, i));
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
