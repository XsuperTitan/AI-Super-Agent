package com.aisuperagent.api;

import com.aisuperagent.application.SystemService;
import com.aisuperagent.domain.Models.PgvectorSmokeResult;
import com.aisuperagent.domain.Models.SystemStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/system")
public class SystemController {
    private final SystemService systemService;

    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping("/status")
    SystemStatus status() {
        return systemService.status();
    }

    @PostMapping("/pgvector-smoke")
    List<PgvectorSmokeResult> pgvectorSmoke() {
        return systemService.pgvectorSmoke();
    }
}

