package com.aisuperagent.application;

import com.aisuperagent.domain.Models.HotItem;
import com.aisuperagent.domain.Models.Report;
import com.aisuperagent.infrastructure.DeepSeekClient;
import com.aisuperagent.infrastructure.HotRepository;
import com.aisuperagent.infrastructure.ReportRepository;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReportService {
    private final HotRepository hotRepository;
    private final ReportRepository reportRepository;
    private final DeepSeekClient deepSeek;

    public ReportService(HotRepository hotRepository, ReportRepository reportRepository, DeepSeekClient deepSeek) {
        this.hotRepository = hotRepository;
        this.reportRepository = reportRepository;
        this.deepSeek = deepSeek;
    }

    public Report createHotReport(String keyword, Integer days) {
        List<HotItem> items = hotRepository.items(keyword, 20);
        String evidence = items.stream()
                .map(item -> "- [%s] %s\n  summary: %s\n  url: %s".formatted(
                        item.source(), item.title(), item.summary(), item.url()))
                .collect(Collectors.joining("\n"));
        String markdown;
        if (deepSeek.configured() && !items.isEmpty()) {
            markdown = deepSeek.complete(List.of(
                    Map.of("role", "system", "content", "你是 AI 热点研究助手，输出 Markdown，不要编造链接。"),
                    Map.of("role", "user", "content", "请基于以下热点生成开发者视角报告：\n" + evidence)
            ));
        } else {
            markdown = fallbackReport(keyword, items);
        }
        return reportRepository.save((keyword == null || keyword.isBlank() ? "AI 热点报告" : keyword + " 热点报告"), markdown);
    }

    public List<Report> reports() {
        return reportRepository.reports();
    }

    public Report report(UUID id) {
        return reportRepository.report(id).orElseThrow();
    }

    private String fallbackReport(String keyword, List<HotItem> items) {
        String title = keyword == null || keyword.isBlank() ? "AI 热点报告" : keyword + " 热点报告";
        return "# " + title + "\n\n生成时间：" + OffsetDateTime.now() + "\n\n"
                + "## 高优先级热点\n\n"
                + items.stream()
                .map(item -> "- **%s**：%s\n  - 来源：%s\n  - 链接：%s".formatted(
                        item.title(), item.summary(), item.source(), item.url()))
                .collect(Collectors.joining("\n"))
                + "\n\n## 备注\n\nDeepSeek 未配置或暂无热点时，系统生成基础 Markdown 报告。";
    }
}

