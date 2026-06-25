package com.aisuperagent.api;

import com.aisuperagent.application.HotService;
import com.aisuperagent.domain.Models.HotCollectRun;
import com.aisuperagent.domain.Models.HotItem;
import com.aisuperagent.domain.Models.HotKeyword;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hot")
public class HotController {
    private final HotService hotService;

    public HotController(HotService hotService) {
        this.hotService = hotService;
    }

    public record CreateKeywordRequest(@NotBlank String name, String description, Integer intervalMinutes) {}
    public record UpdateKeywordRequest(Boolean enabled, String description, Integer intervalMinutes) {}

    @PostMapping("/keywords")
    HotKeyword create(@Valid @RequestBody CreateKeywordRequest request) {
        return hotService.createKeyword(request.name(), request.description(), request.intervalMinutes());
    }

    @GetMapping("/keywords")
    List<HotKeyword> keywords() {
        return hotService.keywords();
    }

    @PatchMapping("/keywords/{id}")
    HotKeyword update(@PathVariable UUID id, @RequestBody UpdateKeywordRequest request) {
        return hotService.updateKeyword(id, request.enabled(), request.description(), request.intervalMinutes());
    }

    @PostMapping("/keywords/{id}/run")
    HotCollectRun run(@PathVariable UUID id) {
        return hotService.run(id);
    }

    @GetMapping("/items")
    List<HotItem> items(@RequestParam(required = false) String keyword,
                        @RequestParam(required = false) Integer limit) {
        return hotService.items(keyword, limit);
    }
}

