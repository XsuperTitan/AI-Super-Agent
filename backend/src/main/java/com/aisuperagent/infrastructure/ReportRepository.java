package com.aisuperagent.infrastructure;

import com.aisuperagent.domain.Models.Report;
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
public class ReportRepository {
    private final JdbcClient jdbc;

    public ReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Report save(String title, String markdown) {
        Report report = new Report(UUID.randomUUID(), title, markdown, OffsetDateTime.now());
        jdbc.sql("INSERT INTO report(id, title, markdown, created_at) VALUES (:id, :title, :markdown, :createdAt)")
                .param("id", report.id())
                .param("title", report.title())
                .param("markdown", report.markdown())
                .param("createdAt", report.createdAt())
                .update();
        return report;
    }

    public List<Report> reports() {
        return jdbc.sql("SELECT * FROM report ORDER BY created_at DESC LIMIT 50")
                .query((RowMapper<Report>) this::report)
                .list();
    }

    public Optional<Report> report(UUID id) {
        return jdbc.sql("SELECT * FROM report WHERE id = :id")
                .param("id", id)
                .query((RowMapper<Report>) this::report)
                .optional();
    }

    private Report report(ResultSet rs, int rowNum) throws SQLException {
        return new Report(
                rs.getObject("id", UUID.class),
                rs.getString("title"),
                rs.getString("markdown"),
                rs.getObject("created_at", OffsetDateTime.class)
        );
    }
}
