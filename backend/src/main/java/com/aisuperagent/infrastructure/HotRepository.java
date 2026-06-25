package com.aisuperagent.infrastructure;

import com.aisuperagent.domain.Models.HotCollectRun;
import com.aisuperagent.domain.Models.HotItem;
import com.aisuperagent.domain.Models.HotKeyword;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class HotRepository {
    private final JdbcClient jdbc;

    public HotRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public HotKeyword createKeyword(String name, String description, int intervalMinutes) {
        HotKeyword keyword = new HotKeyword(UUID.randomUUID(), name.strip(), safe(description), true,
                Math.max(15, intervalMinutes), "[\"web\",\"hackernews\",\"china\"]",
                OffsetDateTime.now(), OffsetDateTime.now());
        jdbc.sql("""
                INSERT INTO hot_keyword(id, name, description, enabled, interval_minutes, sources, created_at, updated_at)
                VALUES (:id, :name, :description, :enabled, :intervalMinutes, CAST(:sources AS jsonb), :createdAt, :updatedAt)
                """)
                .param("id", keyword.id())
                .param("name", keyword.name())
                .param("description", keyword.description())
                .param("enabled", keyword.enabled())
                .param("intervalMinutes", keyword.intervalMinutes())
                .param("sources", keyword.sources())
                .param("createdAt", keyword.createdAt())
                .param("updatedAt", keyword.updatedAt())
                .update();
        return keyword;
    }

    public List<HotKeyword> keywords() {
        return jdbc.sql("SELECT * FROM hot_keyword ORDER BY updated_at DESC")
                .query((RowMapper<HotKeyword>) this::keyword)
                .list();
    }

    public Optional<HotKeyword> keyword(UUID id) {
        return jdbc.sql("SELECT * FROM hot_keyword WHERE id = :id")
                .param("id", id)
                .query((RowMapper<HotKeyword>) this::keyword)
                .optional();
    }

    public Optional<HotKeyword> updateKeyword(UUID id, Boolean enabled, String description, Integer intervalMinutes) {
        HotKeyword current = keyword(id).orElse(null);
        if (current == null) return Optional.empty();
        jdbc.sql("""
                UPDATE hot_keyword
                SET enabled = :enabled,
                    description = :description,
                    interval_minutes = :intervalMinutes,
                    updated_at = :updatedAt
                WHERE id = :id
                """)
                .param("enabled", enabled == null ? current.enabled() : enabled)
                .param("description", description == null ? current.description() : safe(description))
                .param("intervalMinutes", intervalMinutes == null ? current.intervalMinutes() : Math.max(15, intervalMinutes))
                .param("updatedAt", OffsetDateTime.now())
                .param("id", id)
                .update();
        return keyword(id);
    }

    public HotCollectRun startRun(UUID keywordId) {
        HotCollectRun run = new HotCollectRun(UUID.randomUUID(), keywordId, "RUNNING", "",
                0, OffsetDateTime.now(), null);
        jdbc.sql("""
                INSERT INTO hot_collect_run(id, keyword_id, status, message, items_collected, started_at)
                VALUES (:id, :keywordId, :status, :message, :itemsCollected, :startedAt)
                """)
                .param("id", run.id())
                .param("keywordId", keywordId)
                .param("status", run.status())
                .param("message", run.message())
                .param("itemsCollected", run.itemsCollected())
                .param("startedAt", run.startedAt())
                .update();
        return run;
    }

    public void finishRun(UUID runId, String status, String message, int itemsCollected) {
        jdbc.sql("""
                UPDATE hot_collect_run
                SET status = :status, message = :message, items_collected = :itemsCollected, finished_at = :finishedAt
                WHERE id = :id
                """)
                .param("status", status)
                .param("message", safe(message))
                .param("itemsCollected", itemsCollected)
                .param("finishedAt", OffsetDateTime.now())
                .param("id", runId)
                .update();
    }

    public Optional<HotItem> insertItem(HotItem item) {
        try {
            jdbc.sql("""
                    INSERT INTO hot_item(id, keyword_id, source, title, url, raw_content, published_at, collected_at,
                                         relevance_score, importance_score, credibility_score, summary, reason)
                    VALUES (:id, :keywordId, :source, :title, :url, :rawContent, :publishedAt, :collectedAt,
                            :relevanceScore, :importanceScore, :credibilityScore, :summary, :reason)
                    """)
                    .param("id", item.id())
                    .param("keywordId", item.keywordId())
                    .param("source", item.source())
                    .param("title", item.title())
                    .param("url", item.url())
                    .param("rawContent", item.rawContent())
                    .param("publishedAt", item.publishedAt())
                    .param("collectedAt", item.collectedAt())
                    .param("relevanceScore", item.relevanceScore())
                    .param("importanceScore", item.importanceScore())
                    .param("credibilityScore", item.credibilityScore())
                    .param("summary", item.summary())
                    .param("reason", item.reason())
                    .update();
            return Optional.of(item);
        } catch (DuplicateKeyException ignored) {
            return Optional.empty();
        }
    }

    public List<HotItem> items(String keyword, int limit) {
        String query = keyword == null || keyword.isBlank()
                ? """
                SELECT i.* FROM hot_item i
                ORDER BY i.importance_score DESC, i.relevance_score DESC, i.collected_at DESC
                LIMIT :limit
                """
                : """
                SELECT i.* FROM hot_item i
                JOIN hot_keyword k ON k.id = i.keyword_id
                WHERE lower(k.name) LIKE lower(:keyword)
                   OR lower(i.title) LIKE lower(:keyword)
                   OR lower(i.summary) LIKE lower(:keyword)
                ORDER BY i.importance_score DESC, i.relevance_score DESC, i.collected_at DESC
                LIMIT :limit
                """;
        JdbcClient.StatementSpec spec = jdbc.sql(query).param("limit", Math.max(1, Math.min(limit, 100)));
        if (keyword != null && !keyword.isBlank()) {
            spec = spec.param("keyword", "%" + keyword.strip() + "%");
        }
        return spec.query((RowMapper<HotItem>) this::item).list();
    }

    private HotKeyword keyword(ResultSet rs, int rowNum) throws SQLException {
        return new HotKeyword(
                rs.getObject("id", UUID.class),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBoolean("enabled"),
                rs.getInt("interval_minutes"),
                rs.getString("sources"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private HotItem item(ResultSet rs, int rowNum) throws SQLException {
        return new HotItem(
                rs.getObject("id", UUID.class),
                rs.getObject("keyword_id", UUID.class),
                rs.getString("source"),
                rs.getString("title"),
                rs.getString("url"),
                rs.getString("raw_content"),
                rs.getObject("published_at", OffsetDateTime.class),
                rs.getObject("collected_at", OffsetDateTime.class),
                rs.getInt("relevance_score"),
                rs.getInt("importance_score"),
                rs.getInt("credibility_score"),
                rs.getString("summary"),
                rs.getString("reason")
        );
    }

    private String safe(String value) {
        return value == null ? "" : value.strip();
    }
}
