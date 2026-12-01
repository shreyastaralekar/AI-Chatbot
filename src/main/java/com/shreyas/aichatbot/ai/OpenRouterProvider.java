package com.shreyas.aichatbot.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.stream.Stream;

/**
 * OpenRouter (OpenAI-compatible chat completions API), used for the free NVIDIA Nemotron model.
 * Plain JDK HttpClient - no extra dependency. Prompt text is never logged.
 */
@Component
public class OpenRouterProvider implements AiProvider {

    /** One parsed line of the event stream. */
    record SseItem(String text, boolean done) {
        static final SseItem IGNORE = new SseItem(null, false);
        static final SseItem DONE = new SseItem(null, true);
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final String dataCollection;
    private final int maxTokens;

    public OpenRouterProvider(
            @Value("${app.ai.openrouter.api-key:}") String apiKey,
            @Value("${app.ai.openrouter.model:nvidia/nemotron-3.5-super-vl:free}") String model,
            @Value("${app.ai.openrouter.base-url:https://openrouter.ai/api/v1}") String baseUrl,
            @Value("${app.ai.openrouter.data-collection:deny}") String dataCollection,
            @Value("${app.ai.openrouter.max-tokens:4096}") int maxTokens) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.dataCollection = dataCollection == null ? "deny" : dataCollection.trim().toLowerCase();
        this.maxTokens = maxTokens;
    }

    @Override
    public String id() {
        return "openrouter";
    }

    @Override
    public String name() {
        return "Nemotron (free)";
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public boolean isAvailable() {
        return !apiKey.isBlank() && !apiKey.contains("${");
    }

    // ------------------------------------------------------------------ streaming

    @Override
    public Flux<String> stream(List<ChatTurn> turns) {
        return Flux.defer(() -> {
            HttpResponse<Stream<String>> response = send(buildRequest(turns, true), HttpResponse.BodyHandlers.ofLines());
            if (response.statusCode() != 200) {
                response.body().close();
                throw new IllegalStateException("OpenRouter HTTP " + response.statusCode());
            }
            var finished = new java.util.concurrent.atomic.AtomicBoolean();
            return Flux.fromStream(response.body())
                    .map(OpenRouterProvider::parseLine)
                    .takeUntil(SseItem::done)
                    .<String>handle((item, sink) -> {
                        if (item.done()) finished.set(true);
                        else if (item.text() != null && !item.text().isEmpty()) sink.next(item.text());
                    })
                    .concatWith(Flux.defer(() -> finished.get() ? Flux.empty()
                            : Flux.error(new IllegalStateException("OpenRouter stream ended before completion"))));
        }).subscribeOn(Schedulers.boundedElastic());
    }

    // ------------------------------------------------------------------ blocking (titles)

    @Override
    public String complete(List<ChatTurn> turns) {
        HttpResponse<String> response = send(buildRequest(turns, false), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("OpenRouter HTTP " + response.statusCode() + ": " + errorMessage(response.body()));
        }
        try {
            JsonNode root = JSON.readTree(response.body());
            if (root.hasNonNull("error")) {
                throw new IllegalStateException("OpenRouter: " + root.path("error").path("message").asText("error"));
            }
            return root.path("choices").path(0).path("message").path("content").asText("");
        } catch (IOException e) {
            throw new IllegalStateException("OpenRouter returned an unreadable response", e);
        }
    }

    // ------------------------------------------------------------------ helpers

    private HttpRequest buildRequest(List<ChatTurn> turns, boolean stream) {
        ObjectNode body = JSON.createObjectNode();
        body.put("model", model);
        body.put("stream", stream);
        body.put("max_tokens", stream ? maxTokens : Math.min(maxTokens, 512));
        body.put("temperature", 0.7);

        ArrayNode messages = body.putArray("messages");
        for (ChatTurn turn : turns) {
            messages.addObject().put("role", turn.role()).put("content", turn.content());
        }

        // Privacy: by default only route to endpoints that do not store or train on prompts.
        if ("deny".equals(dataCollection)) {
            body.putObject("provider").put("data_collection", "deny");
        }
        // Deliberately NOT sent: any user id, username, e-mail or session id.

        try {
            return HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .timeout(Duration.ofSeconds(60))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .header("Accept", stream ? "text/event-stream" : "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
                    .build();
        } catch (IOException e) {
            throw new IllegalStateException("Could not build the OpenRouter request", e);
        }
    }

    private <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        try {
            return http.send(request, handler);
        } catch (IOException e) {
            throw new IllegalStateException("OpenRouter is unreachable: " + e.getClass().getSimpleName(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Request interrupted", e);
        }
    }

    private static String errorMessage(String body) {
        try {
            String message = JSON.readTree(body).path("error").path("message").asText("");
            if (!message.isBlank()) return truncate(message);
        } catch (IOException ignored) {
            // not JSON
        }
        return truncate(body == null ? "" : body);
    }

    private static String truncate(String text) {
        return text.length() > 200 ? text.substring(0, 200) : text;
    }

    /**
     * Parses one line of the server-sent-event stream.
     * Comment lines (": OPENROUTER PROCESSING"), blank lines and reasoning-only chunks are ignored;
     * "[DONE]" ends the stream; an error object throws.
     */
    static SseItem parseLine(String line) {
        if (line == null) return SseItem.IGNORE;
        String trimmed = line.strip();
        if (trimmed.isEmpty() || trimmed.startsWith(":") || !trimmed.startsWith("data:")) return SseItem.IGNORE;

        String payload = trimmed.substring(5).strip();
        if (payload.equals("[DONE]")) return SseItem.DONE;
        if (payload.isEmpty()) return SseItem.IGNORE;

        try {
            JsonNode node = JSON.readTree(payload);
            if (node.hasNonNull("error")) {
                String message = node.path("error").path("message").asText("provider error");
                throw new IllegalStateException("OpenRouter: " + truncate(message));
            }
            JsonNode content = node.path("choices").path(0).path("delta").path("content");
            if (content.isTextual() && !content.asText().isEmpty()) {
                return new SseItem(content.asText(), false);
            }
            return SseItem.IGNORE;   // role announcements, reasoning deltas, usage chunks
        } catch (IOException e) {
            return SseItem.IGNORE;   // a truncated/garbled line is skipped rather than shown to the user
        }
    }
}
