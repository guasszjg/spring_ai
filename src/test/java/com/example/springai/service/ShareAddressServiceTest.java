package com.example.springai.service;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShareAddressServiceTest {

    @Test
    void shouldUseExplicitShareAddressWithoutTrailingSlash() {
        ShareAddressService service = new ShareAddressService("http://192.168.46.116:8081/");

        assertEquals("http://192.168.46.116:8081",
                service.resolveBaseUrl(new MockHttpServletRequest()));
    }

    @Test
    void shouldKeepNonLocalRequestHost() {
        ShareAddressService service = new ShareAddressService("");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setScheme("https");
        request.setServerName("ai.example.com");
        request.setServerPort(443);

        assertEquals("https://ai.example.com", service.resolveBaseUrl(request));
    }
}
