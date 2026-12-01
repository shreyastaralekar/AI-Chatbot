package com.shreyas.aichatbot.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shreyas.aichatbot.ai.AiEvent;
import com.shreyas.aichatbot.ai.AiRouter;
import com.shreyas.aichatbot.ai.ChatTurn;
import com.shreyas.aichatbot.ai.SystemPrompt;
import com.shreyas.aichatbot.config.CurrentUserProvider;
import com.shreyas.aichatbot.dto.ChatSessionDTO;
import com.shreyas.aichatbot.model.ChatHistory;
import com.shreyas.aichatbot.model.ChatSession;
import com.shreyas.aichatbot.repository.ChatHistoryRepository;
import com.shreyas.aichatbot.repository.ChatSessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import jakarta.persistence.EntityManager;
import com.shreyas.aichatbot.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionTemplate;
import reactor.core.publisher.Mono;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Schedulers;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class SpringAIChatService {

    /** Shown instead of any technical error. Provider names, keys and quotas are never exposed to users. */
    public static final String CALM_FAILURE =
            "I don't know right now \u2014 I couldn't reach the AI. Please try again in a moment.";

    private static final Logger log = LoggerFactory.getLogger(SpringAIChatService.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    private final AiRouter aiRouter;
    private final ChatRateLimiter rateLimiter;
    private final ChatHistoryRepository chatHistoryRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final CurrentUserProvider currentUserProvider;
    private final UserRepository users;
    private final EntityManager entityManager;
    private final TransactionTemplate transactions;

    private record Turn(long id, String completedAnswer, String model, LocalDateTime startedAt) {}

    public SpringAIChatService(
            AiRouter aiRouter,
            ChatRateLimiter rateLimiter,
            ChatHistoryRepository chatHistoryRepository,
            ChatSessionRepository chatSessionRepository,
            CurrentUserProvider currentUserProvider, UserRepository users,
            EntityManager entityManager, TransactionTemplate transactions) {

        this.aiRouter = aiRouter;
        this.rateLimiter = rateLimiter;
        this.chatHistoryRepository = chatHistoryRepository;
        this.chatSessionRepository = chatSessionRepository;
        this.currentUserProvider = currentUserProvider;
        this.users = users;
        this.entityManager = entityManager;
        this.transactions = transactions;
    }

    // =====================================================
    // Models (for the picker in the UI)
    // =====================================================

    public Map<String, Object> getModels() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("default", aiRouter.primaryId());
        body.put("models", aiRouter.describe());
        return body;
    }

    // =====================================================
    // Chat History
    // =====================================================

    public List<ChatHistory> getHistory() {
        String currentUser = currentUserProvider.getUsername();
        return chatHistoryRepository.findByUsernameOrderByCreatedAtDesc(currentUser);
    }

    public List<ChatHistory> getChatBySession(String sessionId) {
        String currentUser = currentUserProvider.getUsername();
        return chatHistoryRepository.findBySessionIdAndUsernameOrderByIdAsc(sessionId, currentUser);
    }

    public List<ChatSessionDTO> getAllSessions() {
        String currentUser = currentUserProvider.getUsername();

        return chatSessionRepository
                .findAllByUsernameOrderByPinnedDescCreatedAtDesc(currentUser)
                .stream()
                .map(session -> new ChatSessionDTO(
                        session.getSessionId(),
                        session.getTitle(),
                        session.isPinned(),
                        session.getCreatedAt()
                ))
                .toList();
    }

    // =====================================================
    // Create Session if Needed
    // =====================================================

    private void ensureSession(String sessionId, String username, long ownerId, String message) {
        var existing = chatSessionRepository.findById(sessionId);
        if (existing.isPresent()) {
            if (!Objects.equals(username, existing.get().getUsername())
                    || !Objects.equals(ownerId, existing.get().getUserId())) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found");
            }
            return;
        }

        entityManager.persist(new ChatSession(sessionId, shortenTitle(message), LocalDateTime.now(), username, ownerId));
    }

    public void togglePin(String sessionId) {
        String currentUser = currentUserProvider.getUsername();

        ChatSession session = chatSessionRepository
                .findBySessionIdAndUsername(sessionId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));

        session.setPinned(!session.isPinned());
        chatSessionRepository.save(session);
    }

    // =====================================================
    // Build the conversation sent to the model
    // =====================================================

    private List<ChatTurn> buildTurns(String message, String sessionId, String username, long beforeId) {
        var history = chatHistoryRepository.findCompletedContext(sessionId, username, beforeId, PageRequest.of(0, 10));
        int selected = 0;
        int remaining = 12_000;
        for (var exchange : history) {
            int length = exchange.getUserMessage().length() + exchange.getAiResponse().length();
            if (length > remaining) break;
            remaining -= length;
            selected++;
        }

        List<ChatTurn> turns = new ArrayList<>();
        turns.add(ChatTurn.system(SystemPrompt.TEXT));
        for (int i = history.size() - 1; i >= history.size() - selected; i--) {
            var chat = history.get(i);
            turns.add(ChatTurn.user(chat.getUserMessage()));
            turns.add(ChatTurn.assistant(chat.getAiResponse()));
        }
        turns.add(ChatTurn.user(message));
        return turns;
    }

    private static String shortenTitle(String text) {
        String single = text.trim().replaceAll("\\s+", " ");
        return single.length() > 30 ? single.substring(0, 30) : single;
    }

    // =====================================================
    // Export
    // =====================================================

    public String exportChat(String sessionId) {

        String currentUser = currentUserProvider.getUsername();

        List<ChatHistory> chats =
                chatHistoryRepository.findBySessionIdAndUsernameOrderByIdAsc(sessionId, currentUser);

        StringBuilder export = new StringBuilder();
        export.append("========== AI Mentor Chat ==========\n\n");

        for (ChatHistory chat : chats) {
            export.append("\uD83D\uDC64 User:\n");
            export.append(chat.getUserMessage());
            export.append("\n\n");

            export.append("\uD83E\uDD16 AI:\n");
            export.append(chat.getAiResponse());
            export.append("\n\n");

            export.append("------------------------------------------\n\n");
        }

        return export.toString();
    }

    public String exportMarkdown(String sessionId) {

        String currentUser = currentUserProvider.getUsername();

        String title = chatSessionRepository
                .findBySessionIdAndUsername(sessionId, currentUser)
                .map(ChatSession::getTitle)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));

        List<ChatHistory> chats =
                chatHistoryRepository.findBySessionIdAndUsernameOrderByIdAsc(sessionId, currentUser);

        StringBuilder md = new StringBuilder("# ").append(title).append("\n\n");

        for (ChatHistory chat : chats) {
            md.append("## You\n\n").append(chat.getUserMessage()).append("\n\n");
            md.append("## AI Mentor\n\n").append(chat.getAiResponse()).append("\n\n---\n\n");
        }

        return md.toString();
    }

    // =====================================================
    // Streaming chat
    // =====================================================

    public Flux<String> streamChat(String message, String sessionId, Long regenerateId,
                                   String requestId, String preferredModel) {
        String username = currentUserProvider.getUsername();
        if (!rateLimiter.tryAcquire(username)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many messages");
        }

        Turn turn = transactions.execute(status -> {
            var user = users.lockByUsername(username)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
            if (regenerateId != null) {
                if (chatSessionRepository.findBySessionIdAndUsername(sessionId, username).isEmpty()) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found");
                }
                var target = findTurn(regenerateId, sessionId, username);
                if (!message.equals(target.getUserMessage()) || target.getState() != ChatHistory.State.COMPLETED) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "This answer cannot be regenerated");
                }
                return new Turn(target.getId(), null, null, null);
            }

            ensureSession(sessionId, username, user.getId(), message);
            var prior = requestId == null ? null : chatHistoryRepository
                    .findByRequestIdAndSessionIdAndUsername(requestId, sessionId, username).orElse(null);
            if (prior != null && !message.equals(prior.getUserMessage())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Request id already used");
            }
            if (prior != null && prior.getState() == ChatHistory.State.COMPLETED) {
                return new Turn(prior.getId(), prior.getAiResponse(), prior.getModel(), null);
            }
            LocalDateTime now = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
            if (prior != null && prior.getState() == ChatHistory.State.PENDING
                    && prior.getCreatedAt().isAfter(now.minusMinutes(5))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This message is already being processed");
            }
            var row = prior == null ? new ChatHistory(sessionId, message, "", now, username) : prior;
            row.setCreatedAt(now);
            row.setRequestId(requestId);
            row.setState(ChatHistory.State.PENDING);
            return new Turn(chatHistoryRepository.saveAndFlush(row).getId(), null, null, now);
        });

        if (turn.completedAnswer() != null) {
            Flux<String> replay = Flux.just(toJson("t", turn.completedAnswer()), done(turn.id()));
            return turn.model() == null ? replay
                    : replay.startWith(toJson(new AiEvent.Model(turn.model(), aiRouter.nameOf(turn.model()), null)));
        }

        return Flux.defer(() -> {
            StringBuilder answer = new StringBuilder();
            AtomicReference<String> usedModel = new AtomicReference<>();
            var context = buildTurns(message, sessionId, username, turn.id());
            return aiRouter.stream(preferredModel, context)
                    .doOnNext(event -> {
                        if (event instanceof AiEvent.Model model) {
                            usedModel.set(model.id());
                        } else if (event instanceof AiEvent.Text text) {
                            answer.append(text.text());
                        }
                    })
                    .map(SpringAIChatService::toJson)
                    .concatWith(Mono.fromCallable(() -> {
                        if (answer.toString().isBlank()) throw new IllegalStateException("Empty response");
                        saveOutcome(turn, sessionId, username, ChatHistory.State.COMPLETED, answer.toString(), usedModel.get());
                        return done(turn.id());
                    }).subscribeOn(Schedulers.boundedElastic()))
                    .timeout(java.time.Duration.ofMinutes(3));
        }).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(error -> Mono.fromCallable(() -> {
                    recordUnfinished(turn, sessionId, username, ChatHistory.State.FAILED);
                    log.warn("Chat generation failed: {}", error.getClass().getSimpleName());
                    return toJson("e", CALM_FAILURE);
                }).subscribeOn(Schedulers.boundedElastic()))
                .doFinally(signal -> {
                    if (signal == SignalType.CANCEL) {
                        Schedulers.boundedElastic().schedule(() ->
                                recordUnfinished(turn, sessionId, username, ChatHistory.State.CANCELLED));
                    }
                });
    }

    private ChatHistory findTurn(long id, String sessionId, String username) {
        return chatHistoryRepository.findByIdAndSessionIdAndUsername(id, sessionId, username)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
    }

    private void saveOutcome(Turn turn, String sessionId, String username, ChatHistory.State state,
                             String answer, String model) {
        transactions.executeWithoutResult(status -> {
            users.lockByUsername(username)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
            var row = findTurn(turn.id(), sessionId, username);
            if (turn.startedAt() != null && (row.getState() != ChatHistory.State.PENDING
                    || !turn.startedAt().equals(row.getCreatedAt()))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Message already updated");
            }
            if (state == ChatHistory.State.COMPLETED) {
                row.setAiResponse(answer);
                row.setModel(model);
            }
            row.setState(state);
        });
    }

    private void recordUnfinished(Turn turn, String sessionId, String username, ChatHistory.State state) {
        if (turn.startedAt() == null) return;
        try {
            saveOutcome(turn, sessionId, username, state, null, null);
        } catch (RuntimeException error) {
            log.debug("Could not record interrupted turn: {}", error.getClass().getSimpleName());
        }
    }

    private static String done(long id) {
        return "{\"done\":" + id + "}";
    }

    private static String toJson(AiEvent event) {
        if (event instanceof AiEvent.Model model) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", model.id());
            body.put("name", model.name());
            if (model.fallbackFrom() != null) {
                body.put("from", model.fallbackFrom());
            }
            try {
                return JSON.writeValueAsString(Map.of("m", body));
            } catch (JsonProcessingException e) {
                return toJson("e", CALM_FAILURE);
            }
        }
        return toJson("t", ((AiEvent.Text) event).text());
    }

    private static String toJson(String key, String value) {
        try {
            return JSON.writeValueAsString(Map.of(key, value));
        } catch (JsonProcessingException e) {
            return "{\"e\":\"" + CALM_FAILURE + "\"}";
        }
    }

    // =====================================================
    // Delete / rename
    // =====================================================

    // Derived delete queries need an active transaction - without it Spring Data throws
    // TransactionRequiredException and the chat is never deleted.
    @Transactional
    public void deleteSession(String sessionId) {
        String currentUser = currentUserProvider.getUsername();

        users.lockByUsername(currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        // Delete all messages first
        chatHistoryRepository.deleteBySessionIdAndUsername(sessionId, currentUser);

        // Delete session
        chatSessionRepository.deleteBySessionIdAndUsername(sessionId, currentUser);
    }

    public void renameSession(String sessionId, String newTitle) {

        String currentUser = currentUserProvider.getUsername();
        ChatSession session = chatSessionRepository
                .findBySessionIdAndUsername(sessionId, currentUser)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Session not found"));

        String cleaned = newTitle == null ? "" : newTitle.trim().replaceAll("\\s+", " ");
        if (cleaned.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title cannot be empty");
        }
        session.setTitle(cleaned.length() > 100 ? cleaned.substring(0, 100) : cleaned);

        chatSessionRepository.save(session);
    }
}
