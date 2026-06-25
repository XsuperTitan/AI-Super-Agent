package com.aisuperagent.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String storageRoot,
        Cors cors,
        DeepSeek deepseek,
        Hot hot
) {
    public record Cors(String allowedOrigins) {}

    public record DeepSeek(String apiKey, String baseUrl, String model, int timeoutSeconds) {
        public boolean configured() {
            return apiKey != null && !apiKey.isBlank()
                    && baseUrl != null && !baseUrl.isBlank()
                    && model != null && !model.isBlank();
        }
    }

    public record Hot(int defaultLimit, int maxAnalysisItems) {}
}

