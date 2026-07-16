package com.example.springai;

import com.example.springai.config.ApiSecurityProperties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.ai.anthropic.api-key=test-model-key",
                "app.security.api-key=test-app-key",
                "app.cors.allowed-origins=https://example.test"
        }
)
@ActiveProfiles("prod")
class SpringAiDemoApplicationTest {

    @Autowired
    private ApiSecurityProperties securityProperties;

    @Test
    void productionContextShouldStartWithSecurityEnabled() {
        assertTrue(securityProperties.isEnabled());
        assertEquals("test-app-key", securityProperties.getApiKey());
        assertEquals(60, securityProperties.getRequestsPerMinute());
    }
}
