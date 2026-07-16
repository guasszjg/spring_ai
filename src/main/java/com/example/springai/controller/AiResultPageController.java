package com.example.springai.controller;

import com.example.springai.service.AiResultPageService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 提供适合微信手机浏览器打开的大模型回复 H5 页面。
 */
@Controller
@RequestMapping("/result")
public class AiResultPageController {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final AiResultPageService resultPageService;

    public AiResultPageController(AiResultPageService resultPageService) {
        this.resultPageService = resultPageService;
    }

    @GetMapping(value = "/{id}", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public ResponseEntity<String> showResult(@PathVariable String id) {
        return resultPageService.find(id)
                .map(result -> ResponseEntity.ok()
                        .cacheControl(CacheControl.noStore())
                        .contentType(MediaType.TEXT_HTML)
                        .body(buildResultPage(result)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND)
                        .cacheControl(CacheControl.noStore())
                        .contentType(MediaType.TEXT_HTML)
                        .body(buildNotFoundPage()));
    }

    private String buildResultPage(AiResultPageService.AiResult result) {
        String safeQuestion = escapeHtml(result.question());
        String safeAnswer = escapeHtml(result.answer());
        String safeTime = escapeHtml(TIME_FORMATTER.format(result.createdAt()));

        return pageTemplate()
                .replace("{{QUESTION}}", safeQuestion)
                .replace("{{ANSWER}}", safeAnswer)
                .replace("{{TIME}}", safeTime);
    }

    /**
     * 模型回复属于不可信文本，放入 HTML 前必须转义，避免被浏览器当成标签或脚本执行。
     */
    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private String buildNotFoundPage() {
        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>回复不存在</title>
                    <style>
                        body { margin: 0; min-height: 100vh; display: grid; place-items: center;
                               font-family: system-ui, sans-serif; background: #f4f7fb; color: #25324b; }
                        main { margin: 24px; padding: 32px; background: white; border-radius: 20px;
                               box-shadow: 0 16px 50px rgba(31, 45, 75, .12); text-align: center; }
                    </style>
                </head>
                <body><main><h1>页面不存在或已过期</h1><p>分享结果只保留 24 小时，应用重启后也会失效。</p></main></body>
                </html>
                """;
    }

    private String pageTemplate() {
        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0, viewport-fit=cover">
                    <meta name="theme-color" content="#5967e8">
                    <title>AI 回复</title>
                    <style>
                        * { box-sizing: border-box; }
                        body { margin: 0; min-height: 100vh; padding: 22px 16px 40px;
                               font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
                               color: #222b45; background: linear-gradient(145deg, #eef1ff, #f8f9ff 52%, #eaf9f4); }
                        main { width: min(100%, 720px); margin: 0 auto; }
                        .brand { display: flex; align-items: center; gap: 10px; margin: 4px 4px 22px;
                                 color: #5260d9; font-weight: 800; letter-spacing: .03em; }
                        .brand-mark { display: grid; place-items: center; width: 38px; height: 38px;
                                      border-radius: 12px; color: white;
                                      background: linear-gradient(135deg, #667eea, #764ba2); }
                        .card { padding: 24px; border: 1px solid rgba(102, 126, 234, .14);
                                border-radius: 24px; background: rgba(255, 255, 255, .92);
                                box-shadow: 0 18px 60px rgba(55, 67, 122, .13); }
                        .label { margin-bottom: 9px; color: #75809b; font-size: 13px; font-weight: 700;
                                 letter-spacing: .08em; text-transform: uppercase; }
                        .question { margin: 0 0 22px; padding: 14px 16px; border-radius: 14px;
                                    color: #46506a; background: #f4f6ff; white-space: pre-wrap;
                                    overflow-wrap: anywhere; line-height: 1.65; }
                        .answer { margin: 0; color: #20283d; font-size: 17px; line-height: 1.85;
                                  white-space: pre-wrap; overflow-wrap: anywhere; }
                        .footer { margin-top: 22px; display: flex; justify-content: space-between;
                                  gap: 12px; color: #8b94aa; font-size: 12px; }
                        .badge { color: #497d6b; font-weight: 700; }
                        @media (max-width: 480px) {
                            body { padding: 14px 12px 30px; }
                            .card { padding: 20px 18px; border-radius: 20px; }
                            .answer { font-size: 16px; }
                            .footer { flex-direction: column; }
                        }
                    </style>
                </head>
                <body>
                    <main>
                        <div class="brand"><span class="brand-mark">AI</span><span>AI 回复</span></div>
                        <article class="card">
                            <div class="label">你的问题</div>
                            <div class="question">{{QUESTION}}</div>
                            <div class="label">AI 最终回复</div>
                            <div class="answer">{{ANSWER}}</div>
                            <div class="footer"><span class="badge">● 已生成</span><span>{{TIME}}</span></div>
                        </article>
                    </main>
                </body>
                </html>
                """;
    }
}
