package com.example.springai.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 临时保存大模型最终回复，为手机端 H5 分享页提供数据。
 *
 * 这是演示用的内存存储：数据在应用重启后丢失，并在 24 小时后过期。
 */
@Service
public class AiResultPageService {

    private static final Duration RESULT_TTL = Duration.ofHours(24);
    private static final int MAX_RESULTS = 200;

    private final Map<String, AiResult> results = new ConcurrentHashMap<>();

    public String save(String question, String answer) {
        removeExpiredResults();
        removeOldestResultWhenFull();

        String id = UUID.randomUUID().toString();
        results.put(id, new AiResult(question, answer, Instant.now()));
        return id;
    }

    public Optional<AiResult> find(String id) {
        AiResult result = results.get(id);
        if (result == null) {
            return Optional.empty();
        }

        if (result.createdAt().plus(RESULT_TTL).isBefore(Instant.now())) {
            results.remove(id);
            return Optional.empty();
        }

        return Optional.of(result);
    }

    private void removeExpiredResults() {
        Instant expiresBefore = Instant.now().minus(RESULT_TTL);
        results.entrySet().removeIf(entry -> entry.getValue().createdAt().isBefore(expiresBefore));
    }

    private void removeOldestResultWhenFull() {
        if (results.size() < MAX_RESULTS) {
            return;
        }

        results.entrySet().stream()
                .min(Comparator.comparing(entry -> entry.getValue().createdAt()))
                .map(Map.Entry::getKey)
                .ifPresent(results::remove);
    }

    public record AiResult(String question, String answer, Instant createdAt) {}
}
