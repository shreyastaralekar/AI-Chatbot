package com.shreyas.aichatbot.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Chooses the model and falls back to the other one when it fails.
 * <p>
 * Streaming rule: a provider may only be replaced while it has not produced any text yet.
 * Once text is flowing to the user, switching models mid-answer would produce a garbled reply.
 */
@Service
public class AiRouter {

    public static final String AUTO = "auto";

    private static final Logger log = LoggerFactory.getLogger(AiRouter.class);

    private final Map<String, AiProvider> providers = new LinkedHashMap<>();
    private final String primaryId;
    private final Duration firstTokenTimeout;
    private final Duration inactivityTimeout;

    public AiRouter(List<AiProvider> all,
                    @Value("${app.ai.primary:gemini}") String primaryId,
                    @Value("${app.ai.first-token-timeout-seconds:60}") int firstTokenSeconds,
                    @Value("${app.ai.inactivity-timeout-seconds:30}") int inactivitySeconds) {
        all.forEach(provider -> providers.put(provider.id(), provider));
        this.primaryId = providers.containsKey(primaryId) ? primaryId : (all.isEmpty() ? "" : all.get(0).id());
        this.firstTokenTimeout = Duration.ofSeconds(Math.max(1, firstTokenSeconds));
        this.inactivityTimeout = Duration.ofSeconds(Math.max(1, inactivitySeconds));
        log.info("AI providers: {} (primary: {})", describeForLog(), this.primaryId);
    }

    public String primaryId() {
        return primaryId;
    }

    /** For the model picker in the UI. */
    public List<Map<String, Object>> describe() {
        List<Map<String, Object>> result = new ArrayList<>();
        providers.values().forEach(p -> {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", p.id());
            entry.put("name", p.name());
            entry.put("model", p.model());
            entry.put("available", p.isAvailable());
            result.add(entry);
        });
        return result;
    }

    public String nameOf(String id) {
        AiProvider provider = providers.get(id);
        return provider == null ? id : provider.name();
    }

    /** Preferred provider first (when valid), then the others; unavailable providers are skipped. */
    public List<AiProvider> chainFor(String preferred) {
        if (preferred != null && !AUTO.equals(preferred)) {
            AiProvider selected = providers.get(preferred);
            return selected != null && selected.isAvailable() ? List.of(selected) : List.of();
        }
        String first = primaryId;
        List<AiProvider> chain = new ArrayList<>();
        AiProvider head = providers.get(first);
        if (head != null && head.isAvailable()) chain.add(head);
        providers.values().stream()
                .filter(p -> p != head && p.isAvailable())
                .forEach(chain::add);
        return chain;
    }

    public Flux<AiEvent> stream(String preferred, List<ChatTurn> turns) {
        List<AiProvider> chain = chainFor(preferred);
        if (chain.isEmpty()) {
            return Flux.error(new AiUnavailableException("No AI provider is configured"));
        }
        return attempt(chain, 0, turns, null);
    }

    private Flux<AiEvent> attempt(List<AiProvider> chain, int index, List<ChatTurn> turns, String failedName) {
        AiProvider provider = chain.get(index);
        AtomicBoolean produced = new AtomicBoolean(false);
        AtomicBoolean announced = new AtomicBoolean(false);

        return Flux.defer(() -> provider.stream(turns))
                .timeout(Mono.delay(firstTokenTimeout), ignored -> Mono.delay(inactivityTimeout))
                .switchIfEmpty(Flux.error(new AiUnavailableException(provider.id() + " returned an empty response")))
                .<AiEvent>flatMapIterable(text -> {
                    produced.set(true);
                    // The first text is preceded by one "which model is answering" event.
                    if (announced.compareAndSet(false, true)) {
                        return List.of(new AiEvent.Model(provider.id(), provider.name(), failedName), new AiEvent.Text(text));
                    }
                    return List.of(new AiEvent.Text(text));
                })
                .onErrorResume(error -> {
                    boolean canSwitch = !produced.get() && index + 1 < chain.size();
                    log.warn("AI provider '{}' failed{}: {}", provider.id(),
                            canSwitch ? ", switching to '" + chain.get(index + 1).id() + "'" : "", error.getClass().getSimpleName());
                    if (canSwitch) {
                        return attempt(chain, index + 1, turns, failedName != null ? failedName : provider.name());
                    }
                    return Flux.error(produced.get() ? error
                            : new AiUnavailableException("All AI providers failed", error));
                });
    }

    /** Blocking completion with the same fallback order (used for short things such as titles). */
    public Optional<String> complete(String preferred, List<ChatTurn> turns) {
        for (AiProvider provider : chainFor(preferred)) {
            try {
                String result = provider.complete(turns);
                if (result != null && !result.isBlank()) {
                    return Optional.of(result);
                }
            } catch (Exception e) {
                log.warn("AI provider '{}' failed to complete: {}", provider.id(), e.getClass().getSimpleName());
            }
        }
        return Optional.empty();
    }

    private String describeForLog() {
        StringBuilder sb = new StringBuilder();
        providers.values().forEach(p -> sb.append(p.id()).append(p.isAvailable() ? "=on " : "=off "));
        return sb.toString().trim();
    }

}
