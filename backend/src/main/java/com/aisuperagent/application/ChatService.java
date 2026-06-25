package com.aisuperagent.application;

import com.aisuperagent.api.ApiException;
import com.aisuperagent.domain.Models.ChatMessage;
import com.aisuperagent.domain.Models.ChatSession;
import com.aisuperagent.infrastructure.ChatRepository;
import com.aisuperagent.infrastructure.DeepSeekClient;
import com.aisuperagent.infrastructure.HotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class ChatService {
    private final ChatRepository chatRepository;
    private final HotRepository hotRepository;
    private final DeepSeekClient deepSeek;

    public ChatService(ChatRepository chatRepository, HotRepository hotRepository, DeepSeekClient deepSeek) {
        this.chatRepository = chatRepository;
        this.hotRepository = hotRepository;
        this.deepSeek = deepSeek;
    }

    public ChatSession createSession(String title) {
        String safeTitle = title == null || title.isBlank() ? "新的智能体会话" : title.strip();
        return chatRepository.createSession(safeTitle.length() > 120 ? safeTitle.substring(0, 120) : safeTitle);
    }

    public List<ChatSession> sessions() {
        return chatRepository.sessions();
    }

    public List<ChatMessage> messages(UUID sessionId) {
        requireSession(sessionId);
        return chatRepository.messages(sessionId);
    }

    public Flux<String> stream(UUID sessionId, String message) {
        requireSession(sessionId);
        if (message == null || message.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MESSAGE_EMPTY", "Message must not be empty.", false);
        }
        chatRepository.addMessage(sessionId, "user", message.strip(), "{}");
        List<Map<String, String>> prompt = buildPrompt(sessionId, message.strip());
        StringBuilder assistant = new StringBuilder();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        return deepSeek.streamChat(prompt)
                .doOnNext(assistant::append)
                .doOnError(failure::set)
                .doFinally(signal -> {
                    if (assistant.isEmpty()) {
                        Throwable error = failure.get();
                        chatRepository.addMessage(sessionId, "assistant",
                                error == null ? "AI 没有返回内容。" : "AI 调用失败：" + error.getMessage(),
                                "{\"status\":\"failed\"}");
                    } else {
                        chatRepository.addMessage(sessionId, "assistant", assistant.toString(),
                                "{\"status\":\"success\",\"model\":\"" + deepSeek.model() + "\"}");
                    }
                });
    }

    private List<Map<String, String>> buildPrompt(UUID sessionId, String currentMessage) {
        List<Map<String, String>> messages = new ArrayList<>();
        String hotContext = "";
        if (currentMessage.contains("热点") || currentMessage.toLowerCase().contains("agent")) {
            hotContext = hotRepository.items(null, 8).stream()
                    .map(item -> "- [%s] %s：%s (%s)".formatted(item.source(), item.title(), item.summary(), item.url()))
                    .reduce("", (left, right) -> left + right + "\n");
        }
        messages.add(Map.of("role", "system", "content", """
                你是用户的 AI 超级智能体，当前 MVP 能力包括：对话、读取热点监控结果、生成学习型总结。
                回答使用简洁中文。涉及热点时优先依据系统提供的热点上下文，不要伪造链接。
                热点上下文：
                """ + (hotContext.isBlank() ? "暂无热点上下文。" : hotContext)));
        chatRepository.messages(sessionId).stream()
                .skip(Math.max(0, chatRepository.messages(sessionId).size() - 10))
                .forEach(item -> messages.add(Map.of("role", role(item.role()), "content", item.content())));
        messages.add(Map.of("role", "user", "content", currentMessage));
        return messages;
    }

    private String role(String value) {
        return "assistant".equals(value) ? "assistant" : "user";
    }

    private void requireSession(UUID sessionId) {
        if (chatRepository.session(sessionId).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND", "Chat session not found.", false);
        }
    }
}

