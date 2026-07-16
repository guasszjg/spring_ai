package com.example.springai.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 通过 Open-Meteo 查询城市的实时天气和当天预报。
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final String GEOCODING_URL =
            "https://geocoding-api.open-meteo.com/v1/search?name=%s&count=1&language=zh&format=json";
    private static final String FORECAST_URL =
            "https://api.open-meteo.com/v1/forecast?latitude=%s&longitude=%s"
                    + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
                    + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max"
                    + "&timezone=auto&forecast_days=1";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public WeatherService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public WeatherResult getTodayWeather(String city) {
        if (city == null || city.isBlank()) {
            return WeatherResult.failure("请告诉我需要查询天气的城市，例如：上海今天天气怎么样？");
        }

        String normalizedCity = city.trim();
        try {
            JsonNode geocoding = getJson(GEOCODING_URL.formatted(
                    URLEncoder.encode(normalizedCity, StandardCharsets.UTF_8)));
            JsonNode locations = geocoding.path("results");
            if (!locations.isArray() || locations.isEmpty()) {
                return WeatherResult.failure("未找到城市“" + normalizedCity + "”，请换一个更具体的城市名称");
            }

            JsonNode location = locations.get(0);
            String locationName = buildLocationName(location);
            double latitude = location.path("latitude").asDouble();
            double longitude = location.path("longitude").asDouble();

            JsonNode forecast = getJson(FORECAST_URL.formatted(latitude, longitude));
            JsonNode current = forecast.path("current");
            JsonNode daily = forecast.path("daily");
            int weatherCode = current.path("weather_code").asInt(-1);

            return new WeatherResult(
                    true,
                    "查询成功",
                    locationName,
                    daily.path("time").path(0).asText(),
                    weatherDescription(weatherCode),
                    current.path("temperature_2m").asDouble(),
                    current.path("apparent_temperature").asDouble(),
                    daily.path("temperature_2m_min").path(0).asDouble(),
                    daily.path("temperature_2m_max").path(0).asDouble(),
                    current.path("relative_humidity_2m").asInt(),
                    daily.path("precipitation_probability_max").path(0).asInt(),
                    current.path("wind_speed_10m").asDouble(),
                    current.path("time").asText()
            );
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("天气查询被中断，city={}", normalizedCity, exception);
            return WeatherResult.failure("天气服务暂时不可用，请稍后再试");
        } catch (IOException | RuntimeException exception) {
            log.warn("天气查询失败，city={}", normalizedCity, exception);
            return WeatherResult.failure("天气服务暂时不可用，请稍后再试");
        }
    }

    private JsonNode getJson(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("天气接口返回 HTTP " + response.statusCode());
        }
        return objectMapper.readTree(response.body());
    }

    private String buildLocationName(JsonNode location) {
        String name = location.path("name").asText();
        String admin1 = location.path("admin1").asText();
        String country = location.path("country").asText();
        if (!admin1.isBlank() && !admin1.equals(name)) {
            return country + " " + admin1 + " " + name;
        }
        return country.isBlank() ? name : country + " " + name;
    }

    private String weatherDescription(int code) {
        return switch (code) {
            case 0 -> "晴";
            case 1 -> "大致晴朗";
            case 2 -> "多云";
            case 3 -> "阴";
            case 45, 48 -> "有雾";
            case 51, 53, 55 -> "毛毛雨";
            case 56, 57 -> "冻毛毛雨";
            case 61, 63, 65 -> "下雨";
            case 66, 67 -> "冻雨";
            case 71, 73, 75, 77 -> "下雪";
            case 80, 81, 82 -> "阵雨";
            case 85, 86 -> "阵雪";
            case 95, 96, 99 -> "雷暴";
            default -> "天气状况未知";
        };
    }

    public record WeatherResult(
            boolean success,
            String message,
            String location,
            String date,
            String weather,
            Double currentTemperatureCelsius,
            Double apparentTemperatureCelsius,
            Double minimumTemperatureCelsius,
            Double maximumTemperatureCelsius,
            Integer relativeHumidityPercent,
            Integer precipitationProbabilityPercent,
            Double windSpeedKmh,
            String observedAt
    ) {
        public static WeatherResult failure(String message) {
            return new WeatherResult(false, message, null, null, null, null, null,
                    null, null, null, null, null, null);
        }
    }
}
