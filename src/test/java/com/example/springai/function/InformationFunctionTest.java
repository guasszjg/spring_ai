package com.example.springai.function;

import com.example.springai.service.WeatherService;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InformationFunctionTest {

    @Test
    void dateToolShouldUseShanghaiDate() throws Exception {
        InformationFunction function = new InformationFunction();
        String json = function.getCurrentDate()
                .call("{\"timezone\":\"Asia/Shanghai\"}");

        String expectedDate = LocalDate.now(ZoneId.of("Asia/Shanghai")).toString();
        assertEquals(expectedDate, new ObjectMapper().readTree(json).path("date").asText());
    }

    @Test
    void weatherShouldAskForCityWhenItIsMissing() {
        WeatherService service = new WeatherService(new ObjectMapper());

        WeatherService.WeatherResult result = service.getTodayWeather(" ");

        assertFalse(result.success());
        assertTrue(result.message().contains("城市"));
    }
}
