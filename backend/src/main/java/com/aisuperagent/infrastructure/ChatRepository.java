package com.aisuperagent.infrastructure;

import com.aisuperagent.domain.Models.ChatMessage;
import com.aisuperagent.domain.Models.ChatSession;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ChatRepository {
    private final JdbcClient jdbc;

    public ChatRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public ChatSession createSession(String title) {
        ChatSession session = new ChatSession(UUID.randomUUID(), title, OffsetDateTime.now(), OffsetDateTime.now());
        jdbc.sql("""
                INSERT INTO chat_session(id, title, created_at, updated_at)
                VALUES (:id, :title, :createdAt, :updatedAt)
                """)
                .param("id", session.id())
                .param("title", session.title())
                .param("createdAt", session.createdAt())
                .param("updatedAt", session.updatedAt())
                .update();
        return session;
    }

    public List<ChatSession> sessions() {
        return jdbc.sql("SELECT * FROM chat_session ORDER BY updated_at DESC")
                .query((RowMapper<ChatSession>) this::session)
                .list();
    }

    public Optional<ChatSession> session(UUID id) {
        return jdbc.sql("SELECT * FROM chat_session WHERE id = :id")
                .param("id", id)
                .query((RowMapper<ChatSession>) this::session)
                .optional();
    }

    public ChatMessage addMessage(UUID sessionId, String role, String content, String metadata) {
        ChatMessage message = new ChatMessage(UUID.randomUUID(), sessionId, role, content,
                metadata == null || metadata.isBlank() ? "{}" : metadata, OffsetDateTime.now());
        jdbc.sql("""
                INSERT INTO chat_message(id, session_id, role, content, metadata, created_at)
                VALUES (:id, :sessionId, :role, :content, CAST(:metadata AS jsonb), :createdAt)
                """)
                .param("id", message.id())
                .param("sessionId", sessionId)
                .param("role", role)
                .param("content", content)
                .param("metadata", message.metadata())
                .param("createdAt", message.createdAt())
                .update();
        jdbc.sql("UPDATE chat_session SET updated_at = :updatedAt WHERE id = :id")
                .param("updatedAt", OffsetDateTime.now())
                .param("id", sessionId)
                .update();
        return message;
    }

    public List<ChatMessage> messages(UUID sessionId) {
        return jdbc.sql("SELECT * FROM chat_message WHERE session_id = :sessionId ORDER BY created_at")
                .param("sessionId", sessionId)
                .query((RowMapper<ChatMessage>) this::message)
                .list();
    }

    private ChatSession session(ResultSet rs, int rowNum) throws SQLException {
        return new ChatSession(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private ChatMessage message(ResultSet rs, int rowNum) throws SQLException {
        return new ChatMessage(
                rs.getObject("id", UUID.class),
                rs.getObject("session_id", UUID.class),
                rs.getString("role"),
                rs.getString("content"),
                rs.getString("metadata"),
                rs.getObject("created_at", OffsetDateTime.class)
        );
    }
}
