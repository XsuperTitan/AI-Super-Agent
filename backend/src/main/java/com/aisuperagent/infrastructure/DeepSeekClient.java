package com.aisuperagent.infrastructure;

import com.aisuperagent.api.ApiException;
import com.aisuperagent.config.AppProperties;
import com.aisuperagent.domain.Models.HotAnalysis;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class DeepSeekClient {
    private final AppProperties properties;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper mapper;

    public DeepSeekClient(AppProperties properties, RestClient.Builder restClientBuilder, ObjectMapper mapper) {
        this.properties = properties;
        this.restClientBuilder = restClientBuilder;
        this.mapper = mapper;
    }

    public boolean configured() {
        return properties.deepseek().configured();
    }

    public String model() {
        return properties.deepseek().model();
    }

    public Flux<String> streamChat(List<Map<String, String>> messages) {
        if (!configured()) {
            return Flux.just("DeepSeek API Key 未配置。请设置 DEEPSEEK_API_KEY 后重试。");
        }
        Map<String, Object> request = baseRequest(messages);
        request.put("stream", true);
        return WebClient.builder()
                .baseUrl(properties.deepseek().baseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.deepseek().apiKey())
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build()
                .post()
                .uri("/chat/completions")
                .bodyValue(request)
                .retrieve()
                .bodyToFlux(String.class)
                .flatMapIterable(this::parseStreamChunk)
                .onErrorResume(exception -> Flux.just("\n[AI 调用失败：" + exception.getMessage() + "]"));
    }

    public String complete(List<Map<String, String>> messages) {
        if (!configured()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DEEPSEEK_NOT_CONFIGURED",
                    "DeepSeek API Key is not configured.", false);
        }
        Map<String, Object> request = baseRequest(messages);
        request.put("stream", false);
        try {
            JsonNode response = restClientBuilder.build()
                    .post()
                    .uri(properties.deepseek().baseUrl() + "/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.deepseek().apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
            return response.path("choices").path(0).path("message").path("content").asText();
        } catch (RestClientResponseException exception) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "DEEPSEEK_REQUEST_FAILED",
                    "DeepSeek request failed: HTTP " + exception.getStatusCode().value(), true, exception);
        }
    }

    public HotAnalysis analyzeHotItem(String keyword, String title, String content, String source) {
        if (!configured()) return HotAnalysis.fallback(keyword, title);
        String prompt = """
                你是 AI 热点监控分析器。请只输出 JSON，字段为 relevanceScore、importanceScore、credibilityScore、summary、reason。
                三个分数都是 0 到 100 的整数。summary 和 reason 使用中文。
                关键词：%s
                来源：%s
                标题：%s
                内容：%s
                """.formatted(keyword, source, title, content);
        try {
            String raw = complete(List.of(
                    Map.of("role", "system", "content", "你只输出合法 JSON，不要使用 Markdown 代码块。"),
                    Map.of("role", "user", "content", prompt)
            ));
            JsonNode json = mapper.readTree(stripFence(raw));
            return new HotAnalysis(
                    clamp(json.path("relevanceScore").asInt(0)),
                    clamp(json.path("importanceScore").asInt(0)),
                    clamp(json.path("credibilityScore").asInt(0)),
                    json.path("summary").asText(""),
                    json.path("reason").asText("")
            );
        } catch (Exception exception) {
            return HotAnalysis.fallback(keyword, title);
        }
    }

    private Map<String, Object> baseRequest(List<Map<String, String>> messages) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", properties.deepseek().model());
        request.put("temperature", 0.2);
        request.put("max_tokens", 4096);
        request.put("messages", messages);
        return request;
    }

    private List<String> parseStreamChunk(String chunk) {
        List<String> values = new ArrayList<>();
        for (String line : chunk.split("\\R")) {
            String trimmed = line.strip();
            if (trimmed.isBlank()) continue;
            String data = trimmed.startsWith("data:")
                    ? trimmed.substring("data:".length()).strip()
                    : trimmed;
            if ("[DONE]".equals(data)) continue;
            try {
                String content = mapper.readTree(data).path("choices").path(0).path("delta").path("content").asText();
                if (!content.isEmpty()) values.add(content);
            } catch (Exception ignored) {
                // SSE chunks can be split by the client; skip malformed partial lines.
            }
        }
        return values;
    }

    private String stripFence(String value) {
        return value == null ? "" : value.replaceFirst("(?s)^```(?:json)?\\s*", "").replaceFirst("(?s)\\s*```$", "");
    }

    private int clamp(int value) {
        return Math.max(0, Math.min(100, value));
    }
}
