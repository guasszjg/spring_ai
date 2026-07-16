package com.example.springai.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 保护会消耗模型额度或修改设备状态的接口，并限制单个客户端的请求频率。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ApiSecurityFilter extends OncePerRequestFilter {

    public static final String API_KEY_HEADER = "X-API-Key";

    private final ApiSecurityProperties properties;
    private final Map<String, RequestWindow> requestWindows = new ConcurrentHashMap<>();

    public ApiSecurityFilter(ApiSecurityProperties properties) {
        this.properties = properties;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
                || !(path.equals("/chat") || path.startsWith("/chat/")
                || path.equals("/device") || path.startsWith("/device/"));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        if (properties.isEnabled() && !hasValidApiKey(request)) {
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED,
                    "unauthorized", "缺少或无效的 X-API-Key");
            return;
        }

        if (isRateLimitExceeded(request)) {
            response.setHeader(HttpHeaders.RETRY_AFTER, "60");
            writeError(response, 429, "rate_limit_exceeded", "请求过于频繁，请稍后再试");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean hasValidApiKey(HttpServletRequest request) {
        String configuredKey = properties.getApiKey();
        String providedKey = request.getHeader(API_KEY_HEADER);
        if (configuredKey == null || configuredKey.isBlank() || providedKey == null) {
            return false;
        }
        return MessageDigest.isEqual(
                configuredKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8));
    }

    private boolean isRateLimitExceeded(HttpServletRequest request) {
        int limit = properties.getRequestsPerMinute();
        if (limit <= 0) {
            return false;
        }

        long currentMinute = Instant.now().getEpochSecond() / 60;
        String key = request.getRemoteAddr();
        RequestWindow window = requestWindows.compute(key, (ignored, existing) -> {
            if (existing == null || existing.minute() != currentMinute) {
                return new RequestWindow(currentMinute, 1);
            }
            return new RequestWindow(currentMinute, existing.count() + 1);
        });

        if (requestWindows.size() > 10_000) {
            requestWindows.entrySet().removeIf(entry -> entry.getValue().minute() < currentMinute);
        }
        return window.count() > limit;
    }

    private void writeError(HttpServletResponse response, int status, String error, String message)
            throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + error + "\",\"message\":\"" + message + "\"}");
    }

    private record RequestWindow(long minute, int count) {}
}
