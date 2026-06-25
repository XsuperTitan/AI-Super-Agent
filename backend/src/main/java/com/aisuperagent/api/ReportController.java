package com.aisuperagent.api;

import com.aisuperagent.application.ReportService;
import com.aisuperagent.domain.Models.Report;
import com.aisuperagent.domain.Models.ReportRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/hot")
    Report createHotReport(@RequestBody(required = false) ReportRequest request) {
        return reportService.createHotReport(request == null ? null : request.keyword(), request == null ? null : request.days());
    }

    @GetMapping
    List<Report> reports() {
        return reportService.reports();
    }

    @GetMapping("/{id}")
    Report report(@PathVariable UUID id) {
        return reportService.report(id);
    }
}

