package com.example.springai.controller;

import com.example.springai.service.AiResultPageService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiResultPageControllerTest {

    @Test
    void shouldRenderSavedAiResultAsSafeMobileHtml() {
        AiResultPageService service = new AiResultPageService();
        AiResultPageController controller = new AiResultPageController(service);
        String id = service.save("设备123456的音量", "设置成功 <script>alert('xss')</script>");

        ResponseEntity<String> response = controller.showResult(id);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("设备123456的音量"));
        assertTrue(response.getBody().contains("&lt;script&gt;"));
        assertFalse(response.getBody().contains("<script>alert"));
    }

    @Test
    void shouldReturn404ForUnknownResult() {
        AiResultPageController controller = new AiResultPageController(new AiResultPageService());

        ResponseEntity<String> response = controller.showResult("missing-id");

        assertEquals(404, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().contains("不存在或已过期"));
    }
}
