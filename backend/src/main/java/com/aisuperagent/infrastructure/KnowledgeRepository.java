package com.aisuperagent.infrastructure;

import com.aisuperagent.domain.Models.PgvectorSmokeResult;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class KnowledgeRepository {
    private final JdbcClient jdbc;

    public KnowledgeRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public UUID insertSmokeChunk() {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO knowledge_chunk(id, title, content, metadata, embedding, created_at)
                VALUES (:id, :title, :content, '{}'::jsonb, CAST(:embedding AS vector), :createdAt)
                """)
                .param("id", id)
                .param("title", "pgvector smoke")
                .param("content", "AI Super Agent pgvector smoke test chunk")
                .param("embedding", vectorLiteral(1024, 0.01))
                .param("createdAt", OffsetDateTime.now())
                .update();
        return id;
    }

    public List<PgvectorSmokeResult> nearestSmokeChunks() {
        return jdbc.sql("""
                SELECT id, title, embedding <=> CAST(:query AS vector) AS distance
                FROM knowledge_chunk
                WHERE embedding IS NOT NULL
                ORDER BY embedding <=> CAST(:query AS vector)
                LIMIT 5
                """)
                .param("query", vectorLiteral(1024, 0.01))
                .query((RowMapper<PgvectorSmokeResult>) this::smoke)
                .list();
    }

    private PgvectorSmokeResult smoke(ResultSet rs, int rowNum) throws SQLException {
        return new PgvectorSmokeResult(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                rs.getDouble("distance")
        );
    }

    private String vectorLiteral(int dimensions, double value) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < dimensions; i++) {
            if (i > 0) builder.append(',');
            builder.append(value);
        }
        return builder.append(']').toString();
    }
}
