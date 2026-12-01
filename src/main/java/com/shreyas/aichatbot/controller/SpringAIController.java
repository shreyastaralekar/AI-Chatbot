package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.dto.ChatSessionDTO;
import com.shreyas.aichatbot.dto.ChatStreamRequest;
import com.shreyas.aichatbot.model.ChatHistory;
import com.shreyas.aichatbot.service.SpringAIChatService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/ai")
public class SpringAIController {

    private static final int MAX_MESSAGE_LENGTH = 8000;
    private static final Pattern SESSION_ID = Pattern.compile("^[A-Za-z0-9-]{8,64}$");
    private static final Set<String> MODELS = Set.of("auto", "gemini", "openrouter");

    private final SpringAIChatService chatService;

    public SpringAIController(SpringAIChatService chatService) {
        this.chatService = chatService;
    }

    // ==========================================
    // Available models (for the picker)
    // ==========================================

    @GetMapping("/models")
    public Map<String, Object> models() {
        return chatService.getModels();
    }

    // ==========================================
    // Streaming Chat
    // POST so the message is in the body and never in a URL / access log.
    // ==========================================

    @PostMapping(
            value = "/chat/stream",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8"
    )
    public Flux<String> streamChat(@RequestBody ChatStreamRequest request) {

        String message = request.getMessage() == null ? "" : request.getMessage().trim();
        if (message.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message is empty");
        }
        if (message.length() > MAX_MESSAGE_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message is too long");
        }
        if (request.getSessionId() == null || !SESSION_ID.matcher(request.getSessionId()).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid session id");
        }
        String model = request.getModel() == null ? "auto" : request.getModel().toLowerCase();
        if (!MODELS.contains(model)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown model");
        }

        String requestId = request.getRequestId();
        if (requestId != null && !SESSION_ID.matcher(requestId).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid request id");
        }
        if (request.isRegenerate() && (request.getTurnId() == null || request.getTurnId() < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A saved turn is required");
        }
        return chatService.streamChat(message, request.getSessionId(),
                request.isRegenerate() ? request.getTurnId() : null, requestId, model);
    }

    // ==========================================
    // All Sessions
    // ==========================================

    @GetMapping("/sessions")
    public List<ChatSessionDTO> getSessions() {
        return chatService.getAllSessions();
    }

    // ==========================================
    // Chat History by Session
    // ==========================================

    @GetMapping("/history/{sessionId}")
    public List<ChatHistory> getHistoryBySession(@PathVariable String sessionId) {
        return chatService.getChatBySession(sessionId);
    }

    // ==========================================
    // Complete Chat History
    // ==========================================

    @GetMapping("/history")
    public List<ChatHistory> getHistory() {
        return chatService.getHistory();
    }

    // ==========================================
    // Rename / Pin / Delete / Export
    // ==========================================

    @PutMapping("/session/{sessionId}")
    public void renameSession(@PathVariable String sessionId, @RequestParam String title) {
        chatService.renameSession(sessionId, title);
    }

    @PutMapping("/session/{sessionId}/pin")
    public void pinSession(@PathVariable String sessionId) {
        chatService.togglePin(sessionId);
    }

    @DeleteMapping("/session/{sessionId}")
    public void deleteSession(@PathVariable String sessionId) {
        chatService.deleteSession(sessionId);
    }

    @GetMapping("/session/{sessionId}/export")
    public String exportChat(@PathVariable String sessionId) {
        return chatService.exportChat(sessionId);
    }

    @GetMapping("/session/{sessionId}/export/markdown")
    public ResponseEntity<String> exportMarkdown(@PathVariable String sessionId) {
        String markdown = chatService.exportMarkdown(sessionId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("ai-mentor-chat.md", StandardCharsets.UTF_8).build().toString())
                .contentType(new MediaType("text", "markdown", StandardCharsets.UTF_8))
                .body(markdown);
    }
}
