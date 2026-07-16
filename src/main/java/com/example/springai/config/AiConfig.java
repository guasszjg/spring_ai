package com.example.springai.config;

import org.springframework.context.annotation.Configuration;

/**
 * AI 配置类
 *
 * Spring AI 2.0.0 通过 application.yml 自动配置
 * 此类用于放置自定义配置逻辑
 */
@Configuration
public class AiConfig {

    // Spring AI 2.0.0 自动配置会读取:
    // spring.ai.anthropic.base-url
    // spring.ai.anthropic.api-key
    // spring.ai.anthropic.chat.options.model
    // spring.ai.anthropic.chat.options.temperature
    // spring.ai.anthropic.chat.options.max-tokens

    // 如需自定义 ChatModel，可在此处添加 @Bean 配置
}
