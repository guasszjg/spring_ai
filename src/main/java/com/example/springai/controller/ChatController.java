package com.example.springai.controller;

import com.example.springai.service.ChatService;
import com.example.springai.service.AiResultPageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;

/**
 * 聊天控制器
 *
 * 提供 REST API 接口用于 AI 对话
 */
@RestController
@RequestMapping("/chat")
@CrossOrigin(origins = "*")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;
    private final AiResultPageService resultPageService;

    public ChatController(ChatService chatService, AiResultPageService resultPageService) {
        this.chatService = chatService;
        this.resultPageService = resultPageService;
    }

    /**
     * 简单对话接口
     *
     * @param message 用户消息
     * @return AI 回复
     */
    @GetMapping
    public Map<String, String> chat(@RequestParam String message) {
        String reply = chatService.chat(message);
        return Map.of(
                "request", message,
                "reply", reply,
                "resultUrl", saveResult(message, reply)
        );
    }

    /**
     * 流式对话接口
     *
     * @param message 用户消息
     * @return 流式响应
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestParam String message) {
        return chatService.chatStream(message);
    }

    /**
     * 保存完成后的流式回复，并返回清理后的答案及 H5 地址。
     */
    @PostMapping("/stream/result")
    public Map<String, String> saveStreamResult(@RequestBody StreamResultRequest request) {
        String reply = chatService.cleanFinalAnswer(request.reply());
        return Map.of(
                "request", request.message(),
                "reply", reply,
                "resultUrl", saveResult(request.message(), reply)
        );
    }

    /**
     * 带角色设定的对话接口
     *
     * @param role    角色描述
     * @param message 用户消息
     * @return AI 回复
     */
    @GetMapping("/role")
    public Map<String, String> chatWithRole(
            @RequestParam(defaultValue = "你是一个有用的AI助手") String role,
            @RequestParam String message) {
        String reply = chatService.chatWithSystem(role, message);
        return Map.of(
                "role", role,
                "request", message,
                "reply", reply,
                "resultUrl", saveResult(message, reply)
        );
    }

    /**
     * POST 方式对话接口
     *
     * @param request 请求体
     * @return AI 回复
     */
    @PostMapping
    public Map<String, String> chatPost(@RequestBody ChatRequest request) {
        String reply;
        if (request.role() != null && !request.role().isEmpty()) {
            reply = chatService.chatWithSystem(request.role(), request.message());
        } else {
            reply = chatService.chat(request.message());
        }
        return Map.of(
                "request", request.message(),
                "reply", reply,
                "resultUrl", saveResult(request.message(), reply)
        );
    }

    /**
     * 设备控制对话接口
     *
     * 支持 Function Calling，AI 会自动识别设备控制意图
     * 例如: "帮我把设备123456的音量设置成30%"
     *
     * @param message 用户消息
     * @return AI 回复（可能包含函数调用结果）
     */
    @GetMapping("/device-control")
    public Map<String, String> chatDeviceControl(@RequestParam String message) {
        log.info("[链路-1 Controller] 收到设备控制请求，message={}", message);
        String reply = chatService.chatWithDeviceControl(message);
        log.info("[链路-7 Controller] 准备把最终结果返回给浏览器，reply={}", reply);
        return Map.of(
                "request", message,
                "reply", reply,
                "resultUrl", saveResult(message, reply)
        );
    }

    private String saveResult(String question, String reply) {
        String id = resultPageService.save(question, reply);
        return "/result/" + id;
    }

    /**
     * 健康检查
     */
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "ok", "service", "Spring AI Demo");
    }

    /**
     * 请求记录
     */
    public record ChatRequest(
            String message,
            String role
    ) {}

    public record StreamResultRequest(
            String message,
            String reply
    ) {}
}
