package com.example.springai.service;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChatServiceTest {

    @Test
    void shouldStreamOnlyContentInsideFinalTag() {
        List<String> result = ChatService.streamFinalAnswer(Flux.just(
                        "内部分析不能泄露<fi",
                        "nal>你好，",
                        "这是安全答案。</final>标签外内容"))
                .collectList()
                .block();

        assertEquals("你好，这是安全答案。", String.join("", result));
    }

    @Test
    void shouldSafelyFallbackWhenModelOmitsFinalTag() {
        List<String> result = ChatService.streamFinalAnswer(Flux.just(
                        "工具调用成功了，设备音量已设置为30%。",
                        "我需要回复用户确认操作结果。"))
                .collectList()
                .block();

        assertEquals("设备音量已设置为30%。", String.join("", result));
    }

    @Test
    void shouldRemoveWeatherAnswerPlanning() {
        String reply = "现在有了所有信息：深圳今天是阵雨，当前温度26.5°C，降水概率100%。"
                + "我需要用中文清晰地组织这些信息，同时保持温暖友好的语气。"
                + "可以给出一些实用建议。现在来回答用户。";

        assertEquals(
                "深圳今天是阵雨，当前温度26.5°C，降水概率100%。",
                ChatService.sanitizeFinalAnswer(reply)
        );
    }

    @Test
    void shouldRemoveToolCallPlanning() {
        String reply = "工具调用成功了，设备音量已设置为90%。我需要用中文回复用户确认操作结果。";

        assertEquals("设备音量已设置为90%。", ChatService.sanitizeFinalAnswer(reply));
    }

    @Test
    void shouldKeepNormalAnswerUnchanged() {
        String reply = "深圳今天有阵雨，建议随身带伞。";

        assertEquals(reply, ChatService.sanitizeFinalAnswer(reply));
    }

    @Test
    void shouldKeepOnlyAnswerAfterOrganizeAnswerMarker() {
        String reply = "用户询问深圳今天的天气情况。根据规则，我需要调用getTodayWeather工具来查询深圳的天气。"
                + "用户明确提供了城市深圳，所以我应该调用工具。现在开始调用工具。"
                + "工具返回了深圳今天的天气信息。我需要将结果整理成自然、简洁的中文回答。"
                + "关键信息包括天气、温度和降水概率。现在来组织回答。"
                + "今天深圳有阵雨，当前气温26.3°C，预计最高温29°C，最低温25.3°C。"
                + "降水概率100%，湿度较高，建议带好雨具。";

        assertEquals(
                "今天深圳有阵雨，当前气温26.3°C，预计最高温29°C，最低温25.3°C。"
                        + "降水概率100%，湿度较高，建议带好雨具。",
                ChatService.sanitizeFinalAnswer(reply)
        );
    }

    @Test
    void shouldRemoveGreetingPlanningBeforeFinalAnswer() {
        String reply = "用户只是简单说“你好”，没有提出具体问题。"
                + "根据我的角色设定，我应该简洁地回应，问候用户。"
                + "你好！有什么可以帮你的吗？";

        assertEquals(
                "你好！有什么可以帮你的吗？",
                ChatService.sanitizeFinalAnswer(reply)
        );
    }

    @Test
    void shouldRemoveAlternativeGreetingPlanning() {
        String reply = "我需要简单回应一下，同时询问用户有什么需要帮助的。"
                + "不需要调用任何工具。"
                + "你好！有什么我可以帮您的吗？";

        assertEquals(
                "你好！有什么我可以帮您的吗？",
                ChatService.sanitizeFinalAnswer(reply)
        );
    }

    @Test
    void shouldOnlyKeepContentInsideFinalTag() {
        String reply = "我需要先分析用户的问题。不需要调用任何工具。"
                + "<final>你好！有什么可以帮你的吗？</final>"
                + "这就是最终回复。";

        assertEquals(
                "你好！有什么可以帮你的吗？",
                ChatService.sanitizeFinalAnswer(reply)
        );
    }
}
