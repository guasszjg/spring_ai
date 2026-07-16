package com.example.springai.config;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiSecurityFilterTest {

    @Test
    void shouldRejectProtectedApiWithoutKey() throws ServletException, IOException {
        ApiSecurityProperties properties = securedProperties();
        ApiSecurityFilter filter = new ApiSecurityFilter(properties);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/device/volume");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(401, response.getStatus());
        assertTrue(response.getContentAsString().contains("unauthorized"));
    }

    @Test
    void shouldAllowProtectedApiWithValidKey() throws ServletException, IOException {
        ApiSecurityProperties properties = securedProperties();
        ApiSecurityFilter filter = new ApiSecurityFilter(properties);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/chat/health");
        request.addHeader(ApiSecurityFilter.API_KEY_HEADER, "test-key");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(200, response.getStatus());
    }

    @Test
    void shouldRateLimitRepeatedRequests() throws ServletException, IOException {
        ApiSecurityProperties properties = new ApiSecurityProperties();
        properties.setRequestsPerMinute(1);
        ApiSecurityFilter filter = new ApiSecurityFilter(properties);

        MockHttpServletRequest firstRequest = new MockHttpServletRequest("GET", "/chat/health");
        firstRequest.setRemoteAddr("192.0.2.1");
        filter.doFilter(firstRequest, new MockHttpServletResponse(), new MockFilterChain());

        MockHttpServletRequest secondRequest = new MockHttpServletRequest("GET", "/chat/health");
        secondRequest.setRemoteAddr("192.0.2.1");
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        filter.doFilter(secondRequest, secondResponse, new MockFilterChain());

        assertEquals(429, secondResponse.getStatus());
        assertEquals("60", secondResponse.getHeader("Retry-After"));
    }

    private ApiSecurityProperties securedProperties() {
        ApiSecurityProperties properties = new ApiSecurityProperties();
        properties.setEnabled(true);
        properties.setApiKey("test-key");
        properties.setRequestsPerMinute(10);
        return properties;
    }
}
