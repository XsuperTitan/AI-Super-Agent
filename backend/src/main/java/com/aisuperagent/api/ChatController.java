package com.aisuperagent.api;

import com.aisuperagent.application.ChatService;
import com.aisuperagent.domain.Models.ChatMessage;
import com.aisuperagent.domain.Models.ChatSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    public record CreateSessionRequest(String title) {}
    public record StreamRequest(@NotBlank String message) {}

    @PostMapping("/sessions")
    ChatSession createSession(@RequestBody(required = false) CreateSessionRequest request) {
        return chatService.createSession(request == null ? null : request.title());
    }

    @GetMapping("/sessions")
    List<ChatSession> sessions() {
        return chatService.sessions();
    }

    @GetMapping("/sessions/{id}/messages")
    List<ChatMessage> messages(@PathVariable UUID id) {
        return chatService.messages(id);
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<String> stream(@RequestParam UUID sessionId, @RequestParam String message) {
        return chatService.stream(sessionId, message);
    }

    @PostMapping(value = "/sessions/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    Flux<String> streamPost(@PathVariable UUID id, @Valid @RequestBody StreamRequest request) {
        return chatService.stream(id, request.message());
    }
}

