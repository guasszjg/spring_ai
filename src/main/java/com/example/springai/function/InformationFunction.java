package com.example.springai.function;

import com.example.springai.service.WeatherService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 日期和天气等实时信息查询工具。
 */
@Configuration
public class InformationFunction {

    private static final Logger log = LoggerFactory.getLogger(InformationFunction.class);
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Shanghai");

    @Bean("getCurrentDate")
    public ToolCallback getCurrentDate() {
        return FunctionToolCallback.builder("getCurrentDate", (DateRequest request) -> {
            ZoneId zoneId = resolveZone(request == null ? null : request.timezone());
            LocalDate today = LocalDate.now(zoneId);
            DateResponse response = new DateResponse(
                    today.toString(),
                    weekdayInChinese(today.getDayOfWeek()),
                    zoneId.getId(),
                    today.getYear(),
                    today.getMonthValue(),
                    today.getDayOfMonth()
            );
            log.info("日期工具查询完成，结果={}", response);
            return response;
        })
                .description("查询真实的当前日期、今天几号和星期几。用户询问今天日期时必须调用本工具，"
                        + "不要根据模型知识猜测。timezone 可选，默认 Asia/Shanghai。")
                .inputType(DateRequest.class)
                .build();
    }

    @Bean("getTodayWeather")
    public ToolCallback getTodayWeather(WeatherService weatherService) {
        return FunctionToolCallback.builder("getTodayWeather", (WeatherRequest request) -> {
            String city = request == null ? null : request.city();
            log.info("天气工具开始查询，city={}", city);
            return weatherService.getTodayWeather(city);
        })
                .description("查询指定城市今天的实时天气、气温、最高最低温和降水概率。"
                        + "只有用户明确提供城市后才调用；如果没有城市，必须先询问用户所在城市。")
                .inputType(WeatherRequest.class)
                .build();
    }

    private ZoneId resolveZone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_ZONE;
        }
        try {
            return ZoneId.of(timezone.trim());
        } catch (DateTimeException exception) {
            return DEFAULT_ZONE;
        }
    }

    private String weekdayInChinese(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "星期一";
            case TUESDAY -> "星期二";
            case WEDNESDAY -> "星期三";
            case THURSDAY -> "星期四";
            case FRIDAY -> "星期五";
            case SATURDAY -> "星期六";
            case SUNDAY -> "星期日";
        };
    }

    public record DateRequest(String timezone) {}

    public record DateResponse(
            String date,
            String weekday,
            String timezone,
            int year,
            int month,
            int day
    ) {}

    public record WeatherRequest(String city) {}
}
