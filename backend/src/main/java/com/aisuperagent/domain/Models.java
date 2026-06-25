package com.aisuperagent.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class Models {
    private Models() {}

    public record ChatSession(UUID id, String title, OffsetDateTime createdAt, OffsetDateTime updatedAt) {}

    public record ChatMessage(UUID id, UUID sessionId, String role, String content,
                              String metadata, OffsetDateTime createdAt) {}

    public record HotKeyword(UUID id, String name, String description, boolean enabled,
                             int intervalMinutes, String sources, OffsetDateTime createdAt,
                             OffsetDateTime updatedAt) {}

    public record HotItem(UUID id, UUID keywordId, String source, String title, String url,
                          String rawContent, OffsetDateTime publishedAt, OffsetDateTime collectedAt,
                          int relevanceScore, int importanceScore, int credibilityScore,
                          String summary, String reason) {}

    public record HotCollectRun(UUID id, UUID keywordId, String status, String message,
                                int itemsCollected, OffsetDateTime startedAt, OffsetDateTime finishedAt) {}

    public record Report(UUID id, String title, String markdown, OffsetDateTime createdAt) {}

    public record KnowledgeChunk(UUID id, String title, String content, String metadata, OffsetDateTime createdAt) {}

    public record HotAnalysis(int relevanceScore, int importanceScore, int credibilityScore,
                              String summary, String reason) {
        public static HotAnalysis fallback(String keyword, String title) {
            int relevance = title.toLowerCase().contains(keyword.toLowerCase()) ? 70 : 45;
            return new HotAnalysis(relevance, 50, 50,
                    "待 AI 深度分析：" + title,
                    "DeepSeek 未配置或分析失败，已使用规则评分。");
        }
    }

    public record SearchResult(String source, String title, String url, String rawContent, OffsetDateTime publishedAt) {}

    public record ReportRequest(String keyword, Integer days) {}

    public record PgvectorSmokeResult(UUID id, String title, double distance) {}

    public record SystemStatus(boolean deepseekConfigured, String model, boolean databaseReachable,
                               boolean pgvectorReady, String storageRoot) {}

    public record ChatCompletion(List<String> chunks, String fullContent) {}
}

