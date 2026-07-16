package com.example.springai.controller;

import com.example.springai.service.ChatService;
import com.example.springai.service.AiResultPageService;
import com.example.springai.service.ShareAddressService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;
import reactor.core.publisher.Flux;

import java.util.Map;

/**
 * 聊天控制器
 *
 * 提供 REST API 接口用于 AI 对话
 */
@RestController
@RequestMapping("/chat")
@Validated
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;
    private final AiResultPageService resultPageService;
    private final ShareAddressService shareAddressService;

    public ChatController(
            ChatService chatService,
            AiResultPageService resultPageService,
            ShareAddressService shareAddressService) {
        this.chatService = chatService;
        this.resultPageService = resultPageService;
        this.shareAddressService = shareAddressService;
    }

    /**
     * 简单对话接口
     *
     * @param message 用户消息
     * @return AI 回复
     */
    @GetMapping
    public Map<String, String> chat(
            @RequestParam @NotBlank @Size(max = 4000) String message) {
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
    public Flux<String> chatStream(
            @RequestParam @NotBlank @Size(max = 4000) String message) {
        return chatService.chatStream(message);
    }

    /**
     * 保存完成后的流式回复，并返回清理后的答案及 H5 地址。
     */
    @PostMapping("/stream/result")
    public Map<String, String> saveStreamResult(@Valid @RequestBody StreamResultRequest request) {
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
            @RequestParam(defaultValue = "你是一个有用的AI助手") @Size(max = 2000) String role,
            @RequestParam @NotBlank @Size(max = 4000) String message) {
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
    public Map<String, String> chatPost(@Valid @RequestBody ChatRequest request) {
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
    @PostMapping("/device-control")
    public Map<String, String> chatDeviceControl(@Valid @RequestBody MessageRequest request) {
        String message = request.message();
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

    @GetMapping("/share-base-url")
    public Map<String, String> shareBaseUrl(HttpServletRequest request) {
        return Map.of("baseUrl", shareAddressService.resolveBaseUrl(request));
    }

    /**
     * 请求记录
     */
    public record ChatRequest(
            @NotBlank @Size(max = 4000) String message,
            @Size(max = 2000) String role
    ) {}

    public record StreamResultRequest(
            @NotBlank @Size(max = 4000) String message,
            @NotBlank @Size(max = 65535) String reply
    ) {}

    public record MessageRequest(
            @NotBlank @Size(max = 4000) String message
    ) {}
}
