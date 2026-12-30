package com.campusmarket.app.module.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 火山引擎 Coding Plan 模型客户端（chat completions，OpenAI 兼容）。
 *
 * <p><b>端点必须是 {@code /api/coding/v3}</b>：标准 {@code /api/v3} 对该订阅模型报
 * {@code ModelNotOpen}（原项目实测）。
 *
 * <p><b>默认模型 {@code doubao-seed-2-1-lite-260915}</b>：同订阅下可关闭思考
 * （{@code thinking.type=disabled}），纯文本约 1.2s、带图约 3.2s，且支持图片输入
 * （{@code input_modalities=[text,image]}）。glm 系**不能**加该参数（400 InvalidParameter），
 * 所以按模型名前缀判断，glm 保持原样。
 *
 * <p><b>失败一律抛 {@link AiException}</b>，由 {@code AiService} 捕获后降级规则模板；
 * HTTP 绝不进事务、绝不阻断发布（FR-1003）。
 */
@Component
public class AiClient {

    private static final Logger log = LoggerFactory.getLogger(AiClient.class);

    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutMs;
    private final HttpClient http;
    private final ObjectMapper objectMapper;

    public AiClient(@Value("${cm.ai.base-url}") String baseUrl,
                    @Value("${cm.ai.api-key:}") String apiKey,
                    @Value("${cm.ai.model}") String model,
                    @Value("${cm.ai.timeout-ms:12000}") int timeoutMs,
                    ObjectMapper objectMapper) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");
        this.apiKey = apiKey == null ? "" : apiKey;
        this.model = model;
        this.timeoutMs = timeoutMs;
        this.objectMapper = objectMapper;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.min(timeoutMs, 3000)))
                .build();
    }

    /** 是否具备调用条件（key 已配置且总开关打开由配置侧决定；这里只看 key） */
    public boolean available() {
        return !apiKey.isBlank();
    }

    public String model() {
        return model;
    }

    /**
     * 单轮纯文本对话。返回首条回复文本；任何失败抛 {@link AiException}。
     */
    public String chat(String systemPrompt, String userPrompt) {
        return send(systemPrompt, userPrompt);
    }

    /**
     * 单轮对话 + 一张图（{@code data:image/jpeg;base64,...}）。失败抛 {@link AiException}。
     */
    public String chatWithImage(String systemPrompt, String userPrompt, String imageDataUrl) {
        List<Map<String, Object>> content = List.of(
                Map.of("type", "image_url", "image_url", Map.of("url", imageDataUrl)),
                Map.of("type", "text", "text", userPrompt));
        return send(systemPrompt, content);
    }

    /** @param userContent 纯文本字符串，或多模态的 content 数组 */
    private String send(String systemPrompt, Object userContent) {
        if (!available()) {
            throw new AiException("AI key 未配置");
        }
        long start = System.currentTimeMillis();
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("messages", List.of(
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userContent)));
            // 关思考后 1200 足够「标题 + 描述」；glm 系关不掉，思考 token 计入 max_tokens，需更大
            body.put("max_tokens", model.startsWith("glm") ? 2000 : 1200);
            body.put("temperature", 0.6);
            if (model.startsWith("doubao")) {
                // glm 加 thinking 参数直接 400 InvalidParameter，只有 doubao 系可关
                body.put("thinking", Map.of("type", "disabled"));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> resp = http.send(request, HttpResponse.BodyHandlers.ofString());
            long cost = System.currentTimeMillis() - start;
            if (resp.statusCode() != 200) {
                throw new AiException("HTTP " + resp.statusCode() + " " + truncate(resp.body()));
            }
            JsonNode root = objectMapper.readTree(resp.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                throw new AiException("空回复 " + truncate(resp.body()));
            }
            log.info("AI 调用成功 model={} costMs={} len={} vision={}", model, cost,
                    content.asText().length(), userContent instanceof List);
            return content.asText();
        } catch (AiException e) {
            throw e;
        } catch (Exception e) {
            long cost = System.currentTimeMillis() - start;
            throw new AiException("AI 调用失败(" + cost + "ms): " + e.getMessage(), e);
        }
    }

    private static String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() > 200 ? s.substring(0, 200) : s;
    }

    /** AI 调用失败（网络/超时/HTTP 错误/空回复） */
    public static class AiException extends RuntimeException {
        public AiException(String message) {
            super(message);
        }

        public AiException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
