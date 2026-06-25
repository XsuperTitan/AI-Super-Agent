package com.aisuperagent.application;

import com.aisuperagent.config.AppProperties;
import com.aisuperagent.domain.Models.PgvectorSmokeResult;
import com.aisuperagent.domain.Models.SystemStatus;
import com.aisuperagent.infrastructure.DeepSeekClient;
import com.aisuperagent.infrastructure.KnowledgeRepository;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SystemService {
    private final JdbcClient jdbc;
    private final DeepSeekClient deepSeek;
    private final KnowledgeRepository knowledgeRepository;
    private final AppProperties properties;

    public SystemService(JdbcClient jdbc, DeepSeekClient deepSeek,
                         KnowledgeRepository knowledgeRepository, AppProperties properties) {
        this.jdbc = jdbc;
        this.deepSeek = deepSeek;
        this.knowledgeRepository = knowledgeRepository;
        this.properties = properties;
    }

    public SystemStatus status() {
        boolean database = false;
        boolean pgvector = false;
        try {
            Integer value = jdbc.sql("SELECT 1").query(Integer.class).single();
            database = value == 1;
            String ext = jdbc.sql("SELECT extname FROM pg_extension WHERE extname = 'vector'")
                    .query(String.class)
                    .optional()
                    .orElse("");
            pgvector = "vector".equals(ext);
        } catch (Exception ignored) {
            database = false;
        }
        return new SystemStatus(deepSeek.configured(), deepSeek.model(), database, pgvector, properties.storageRoot());
    }

    public List<PgvectorSmokeResult> pgvectorSmoke() {
        knowledgeRepository.insertSmokeChunk();
        return knowledgeRepository.nearestSmokeChunks();
    }
}

