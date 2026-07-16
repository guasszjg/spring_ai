package com.example.springai.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Qualifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * AI 聊天服务
 *
 * 封装 Spring AI 的 ChatClient 调用，支持 Function Calling
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final String FINAL_ANSWER_SYSTEM_PROMPT = """
            你是直接面向用户的中文助手。你的输出会原样展示给用户。
            只输出最终答案，不得输出分析过程、思考过程、回答计划、工具调用过程或自我指令。
            禁止出现“我需要……”“现在来回答用户”“可以给出……建议”“工具调用成功”等幕后描述。
            最终给用户看的答案必须且只能放在 <final> 和 </final> 之间，标签外不得输出任何内容。
            示例：<final>你好！有什么可以帮你的吗？</final>
            调用工具后，直接把工具结果整理成自然、简洁的中文答案。
            天气回答优先说明天气、温度和降水情况，必要时附上一句实用建议，不要罗列无关过程。
            日期回答直接说明年月日和星期。
            """;

    private final ChatClient chatClient;
    private final ToolCallback setDeviceVolume;
    private final ToolCallback getDeviceVolume;
    private final ToolCallback getCurrentDate;
    private final ToolCallback getTodayWeather;

    /**
     * 构造函数，注入 ChatModel
     *
     * Function Calling 通过 Spring AI 2.0 ToolCallback API 注册
     */
    public ChatService(
            ChatModel chatModel,
            @Qualifier("setDeviceVolume") ToolCallback setDeviceVolume,
            @Qualifier("getDeviceVolume") ToolCallback getDeviceVolume,
            @Qualifier("getCurrentDate") ToolCallback getCurrentDate,
            @Qualifier("getTodayWeather") ToolCallback getTodayWeather) {
        this.chatClient = ChatClient.builder(chatModel).build();
        this.setDeviceVolume = setDeviceVolume;
        this.getDeviceVolume = getDeviceVolume;
        this.getCurrentDate = getCurrentDate;
        this.getTodayWeather = getTodayWeather;
    }

    /**
     * 简单对话
     *
     * @param message 用户消息
     * @return AI 回复
     */
    public String chat(String message) {
        String reply = this.chatClient.prompt()
                .system(FINAL_ANSWER_SYSTEM_PROMPT)
                .user(message)
                .tools(getCurrentDate, getTodayWeather)
                .call()
                .content();
        return sanitizeFinalAnswer(reply);
    }

    /**
     * 带系统提示的对话
     *
     * @param systemPrompt 系统提示
     * @param userMessage  用户消息
     * @return AI 回复
     */
    public String chatWithSystem(String systemPrompt, String userMessage) {
        String reply = this.chatClient.prompt()
                .system(FINAL_ANSWER_SYSTEM_PROMPT + "\n额外角色要求：\n" + systemPrompt)
                .user(userMessage)
                .tools(getCurrentDate, getTodayWeather)
                .call()
                .content();
        return sanitizeFinalAnswer(reply);
    }

    /**
     * 流式对话
     *
     * @param message 用户消息
     * @return 流式响应
     */
    public Flux<String> chatStream(String message) {
        Flux<String> modelOutput = this.chatClient.prompt()
                .system(FINAL_ANSWER_SYSTEM_PROMPT)
                .user(message)
                .tools(getCurrentDate, getTodayWeather)
                .stream()
                .content();

        return streamFinalAnswer(modelOutput);
    }

    /**
     * 流式响应在所有片段拼接完成后调用，统一执行最终答案清理。
     */
    public String cleanFinalAnswer(String reply) {
        return sanitizeFinalAnswer(reply);
    }

    /**
     * 多轮对话
     *
     * @param messages 消息列表
     * @return AI 回复
     */
    public String chatWithHistory(List<Message> messages) {
        String reply = this.chatClient.prompt()
                .system(FINAL_ANSWER_SYSTEM_PROMPT)
                .messages(messages.toArray(new Message[0]))
                .tools(getCurrentDate, getTodayWeather)
                .call()
                .content();
        return sanitizeFinalAnswer(reply);
    }

    /**
     * 设备控制对话（带 Function Calling）
     *
     * AI 会自动识别设备控制意图并调用相应函数
     *
     * @param message 用户消息
     * @return AI 回复
     */
    public String chatWithDeviceControl(String message) {
        String systemPrompt = FINAL_ANSWER_SYSTEM_PROMPT
                + "\n你是一个智能设备控制助手。当用户要求控制设备音量时，"
                + "你需要调用相应的工具来执行操作。请用中文回复。";

        log.debug("[链路-2 ChatService] 开始设备控制模型调用，messageLength={}", message.length());

        String reply = this.chatClient.prompt()
                .system(systemPrompt)
                .user(message)
                .tools(setDeviceVolume, getDeviceVolume)
                .call()
                .content();

        // ChatClient 会在内部完成“模型选择工具 -> 执行工具 -> 再次调用模型”的循环。
        // 因此这里拿到的是工具执行完成后，大模型生成的最终自然语言回复。
        String finalAnswer = sanitizeFinalAnswer(reply);
        log.debug("[链路-6 ChatService] 设备控制模型调用完成，replyLength={}", finalAnswer.length());
        return finalAnswer;
    }

    /**
     * 真正按模型片段输出，但只允许 &lt;final&gt; 标签内的内容离开服务端。
     * 不遵守标签协议的模型回复会在结束后经过原有清理逻辑再一次性返回。
     */
    static Flux<String> streamFinalAnswer(Flux<String> modelOutput) {
        return Flux.defer(() -> {
            FinalAnswerStreamFilter filter = new FinalAnswerStreamFilter();
            Flux<String> streamed = modelOutput.handle((part, sink) -> {
                String safePart = filter.accept(part);
                if (safePart != null && !safePart.isEmpty()) {
                    sink.next(safePart);
                }
            });
            return streamed.concatWith(Flux.defer(() -> {
                String finalPart = filter.finish();
                return finalPart == null || finalPart.isEmpty() ? Flux.empty() : Flux.just(finalPart);
            }));
        });
    }

    /**
     * 清除少数模型可能混入最终回复的回答计划。系统提示是第一层约束，
     * 此处作为兜底，只处理特征明确的元话语，避免改写正常答案。
     */
    static String sanitizeFinalAnswer(String reply) {
        if (reply == null || reply.isBlank()) {
            return reply;
        }

        String cleaned = reply.trim();

        // 优先采用明确的最终答案协议。即使模型在标签外输出了思考，也不会展示给用户。
        String taggedAnswer = extractTaggedFinalAnswer(cleaned);
        if (taggedAnswer != null) {
            return taggedAnswer;
        }

        // 如果明确的最终回答标记后还有内容，直接保留标记后的真正答案。
        cleaned = extractAnswerAfterLastMarker(cleaned,
                "现在来回答用户",
                "现在来组织回答",
                "最终回答如下",
                "下面是最终回答",
                "给用户的最终回答");

        // 实际信息之后出现回答计划时，截掉计划及其后续内容。
        int metaIndex = firstPositiveIndex(cleaned,
                "我需要用", "我需要向", "我需要清晰", "我需要组织",
                "我需要回复", "可以给出一些", "现在来回答用户");
        if (metaIndex > 0) {
            cleaned = cleaned.substring(0, metaIndex).trim();
        }

        cleaned = cleaned
                .replaceFirst("^现在有了(?:所有|足够的)?信息[：:]\\s*", "")
                .replaceFirst("^工具调用成功(?:了)?[，,:：\\s]*", "")
                .trim();

        // 清除模型放在答案前面的逐句自述，例如：
        // “用户只是简单说……。根据我的角色设定，我应该……。你好！……”
        cleaned = removeLeadingMetaSentences(cleaned);

        return cleaned.isBlank() ? reply.trim() : cleaned;
    }

    private static String removeLeadingMetaSentences(String text) {
        String[] sentences = text.split("(?<=[。！？!?])");
        int firstAnswerSentence = 0;
        while (firstAnswerSentence < sentences.length
                && isMetaSentence(sentences[firstAnswerSentence])) {
            firstAnswerSentence++;
        }

        if (firstAnswerSentence == 0 || firstAnswerSentence == sentences.length) {
            return text;
        }

        return String.join("", java.util.Arrays.copyOfRange(
                sentences, firstAnswerSentence, sentences.length)).trim();
    }

    private static boolean isMetaSentence(String sentence) {
        String value = sentence.trim();
        return value.startsWith("用户只是")
                || value.startsWith("用户仅仅")
                || value.startsWith("用户没有")
                || value.contains("没有提出具体问题")
                || value.contains("根据我的角色设定")
                || value.contains("根据角色设定")
                || value.contains("我应该简洁地回应")
                || value.contains("我应该回复")
                || value.contains("我应该问候")
                || value.contains("问候用户")
                || value.contains("回复用户确认")
                || value.matches("^我需要.*(?:回应|回复|回答|询问|确认|说明|告诉|组织).*")
                || value.matches("^(?:我)?不需要调用任何工具.*")
                || value.matches("^(?:我)?需要调用.*工具.*");
    }

    private static String extractTaggedFinalAnswer(String text) {
        String lowerCaseText = text.toLowerCase(java.util.Locale.ROOT);
        String openTag = "<final>";
        String closeTag = "</final>";
        int start = lowerCaseText.lastIndexOf(openTag);
        if (start < 0) {
            return null;
        }

        start += openTag.length();
        int end = lowerCaseText.indexOf(closeTag, start);
        String answer = (end >= 0 ? text.substring(start, end) : text.substring(start)).trim();
        return answer.isBlank() ? null : answer;
    }

    private static final class FinalAnswerStreamFilter {
        private static final String OPEN_TAG = "<final>";
        private static final String CLOSE_TAG = "</final>";

        private final StringBuilder buffer = new StringBuilder();
        private State state = State.WAITING_FOR_FINAL;

        String accept(String part) {
            if (part == null || part.isEmpty() || state == State.CLOSED) {
                return null;
            }
            buffer.append(part);

            if (state == State.WAITING_FOR_FINAL) {
                int openIndex = indexOfIgnoreCase(buffer, OPEN_TAG);
                if (openIndex < 0) {
                    return null;
                }
                buffer.delete(0, openIndex + OPEN_TAG.length());
                state = State.IN_FINAL;
            }

            int closeIndex = indexOfIgnoreCase(buffer, CLOSE_TAG);
            if (closeIndex >= 0) {
                String result = buffer.substring(0, closeIndex);
                buffer.setLength(0);
                state = State.CLOSED;
                return result;
            }

            int safeLength = Math.max(0, buffer.length() - (CLOSE_TAG.length() - 1));
            if (safeLength == 0) {
                return null;
            }
            String result = buffer.substring(0, safeLength);
            buffer.delete(0, safeLength);
            return result;
        }

        String finish() {
            if (state == State.CLOSED) {
                return null;
            }
            String remaining = buffer.toString();
            buffer.setLength(0);
            if (state == State.IN_FINAL) {
                state = State.CLOSED;
                return remaining;
            }
            state = State.CLOSED;
            return sanitizeFinalAnswer(remaining);
        }

        private static int indexOfIgnoreCase(StringBuilder value, String target) {
            return value.toString().toLowerCase(java.util.Locale.ROOT).indexOf(target);
        }

        private enum State { WAITING_FOR_FINAL, IN_FINAL, CLOSED }
    }

    private static int firstPositiveIndex(String text, String... markers) {
        int result = -1;
        for (String marker : markers) {
            int index = text.indexOf(marker);
            if (index > 0 && (result < 0 || index < result)) {
                result = index;
            }
        }
        return result;
    }

    private static String extractAnswerAfterLastMarker(String text, String... markers) {
        int lastIndex = -1;
        String lastMarker = null;
        for (String marker : markers) {
            int index = text.lastIndexOf(marker);
            if (index > lastIndex) {
                lastIndex = index;
                lastMarker = marker;
            }
        }

        if (lastMarker == null) {
            return text;
        }

        String answer = text.substring(lastIndex + lastMarker.length())
                .replaceFirst("^[：:，,。；;\\s]+", "")
                .trim();
        return answer.isBlank() ? text : answer;
    }

    /**
     * 获取 ChatClient 实例
     *
     * @return ChatClient
     */
    public ChatClient getChatClient() {
        return this.chatClient;
    }
}
