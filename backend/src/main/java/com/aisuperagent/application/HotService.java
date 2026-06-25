package com.aisuperagent.application;

import com.aisuperagent.api.ApiException;
import com.aisuperagent.config.AppProperties;
import com.aisuperagent.domain.Models.HotAnalysis;
import com.aisuperagent.domain.Models.HotCollectRun;
import com.aisuperagent.domain.Models.HotItem;
import com.aisuperagent.domain.Models.HotKeyword;
import com.aisuperagent.domain.Models.SearchResult;
import com.aisuperagent.infrastructure.DeepSeekClient;
import com.aisuperagent.infrastructure.HotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class HotService {
    private final HotRepository repository;
    private final DeepSeekClient deepSeek;
    private final RestClient.Builder restClientBuilder;
    private final AppProperties properties;

    public HotService(HotRepository repository, DeepSeekClient deepSeek,
                      RestClient.Builder restClientBuilder, AppProperties properties) {
        this.repository = repository;
        this.deepSeek = deepSeek;
        this.restClientBuilder = restClientBuilder;
        this.properties = properties;
    }

    public HotKeyword createKeyword(String name, String description, Integer intervalMinutes) {
        if (name == null || name.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "KEYWORD_EMPTY", "Keyword name is required.", false);
        }
        return repository.createKeyword(name, description, intervalMinutes == null ? 360 : intervalMinutes);
    }

    public List<HotKeyword> keywords() {
        return repository.keywords();
    }

    public HotKeyword updateKeyword(UUID id, Boolean enabled, String description, Integer intervalMinutes) {
        return repository.updateKeyword(id, enabled, description, intervalMinutes)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "KEYWORD_NOT_FOUND",
                        "Hot keyword not found.", false));
    }

    public HotCollectRun run(UUID keywordId) {
        HotKeyword keyword = repository.keyword(keywordId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "KEYWORD_NOT_FOUND",
                        "Hot keyword not found.", false));
        HotCollectRun run = repository.startRun(keywordId);
        int inserted = 0;
        try {
            List<SearchResult> results = collect(keyword.name());
            int max = Math.min(results.size(), properties.hot().maxAnalysisItems());
            for (SearchResult result : results.subList(0, max)) {
                HotAnalysis analysis = deepSeek.analyzeHotItem(keyword.name(), result.title(), result.rawContent(), result.source());
                HotItem item = new HotItem(UUID.randomUUID(), keyword.id(), result.source(), result.title(), result.url(),
                        result.rawContent(), result.publishedAt(), OffsetDateTime.now(),
                        analysis.relevanceScore(), analysis.importanceScore(), analysis.credibilityScore(),
                        analysis.summary(), analysis.reason());
                if (repository.insertItem(item).isPresent()) inserted++;
            }
            repository.finishRun(run.id(), "SUCCESS", "Collected " + inserted + " new items.", inserted);
            return new HotCollectRun(run.id(), run.keywordId(), "SUCCESS", "Collected " + inserted + " new items.",
                    inserted, run.startedAt(), OffsetDateTime.now());
        } catch (RuntimeException exception) {
            repository.finishRun(run.id(), "FAILED", exception.getMessage(), inserted);
            throw exception;
        }
    }

    public List<HotItem> items(String keyword, Integer limit) {
        return repository.items(keyword, limit == null ? properties.hot().defaultLimit() : limit);
    }

    private List<SearchResult> collect(String keyword) {
        List<SearchResult> results = new ArrayList<>();
        results.addAll(hackerNews(keyword));
        results.addAll(seedSearch(keyword));
        return results;
    }

    @SuppressWarnings("unchecked")
    private List<SearchResult> hackerNews(String keyword) {
        try {
            Map<String, Object> response = restClientBuilder.build().get()
                    .uri("https://hn.algolia.com/api/v1/search?query={keyword}&tags=story&hitsPerPage=5", keyword)
                    .retrieve()
                    .body(Map.class);
            Object hits = response == null ? null : response.get("hits");
            if (!(hits instanceof List<?> list)) return List.of();
            return list.stream()
                    .filter(Map.class::isInstance)
                    .map(Map.class::cast)
                    .map(hit -> new SearchResult(
                            "hackernews",
                            text(hit.get("title"), text(hit.get("story_title"), keyword)),
                            text(hit.get("url"), "https://news.ycombinator.com/item?id=" + text(hit.get("objectID"), "")),
                            text(hit.get("title"), "") + "\n" + text(hit.get("story_text"), ""),
                            OffsetDateTime.now()
                    ))
                    .filter(item -> !item.title().isBlank() && !item.url().isBlank())
                    .toList();
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<SearchResult> seedSearch(String keyword) {
        OffsetDateTime now = OffsetDateTime.now();
        return List.of(
                new SearchResult("web", keyword + " 最新进展追踪",
                        "https://www.google.com/search?q=" + keyword.replace(" ", "+"),
                        "通用搜索占位结果，用于 MVP 验证热点分析、入库和报告链路。", now),
                new SearchResult("china", keyword + " 中文社区讨论",
                        "https://www.bing.com/search?q=" + keyword.replace(" ", "+"),
                        "中文搜索占位结果，用于后续替换为真实中文数据源适配器。", now)
        );
    }

    private String text(Object value, String fallback) {
        return value == null ? fallback : String.valueOf(value);
    }
}

