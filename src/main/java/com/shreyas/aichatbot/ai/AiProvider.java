package com.shreyas.aichatbot.ai;

import reactor.core.publisher.Flux;

import java.util.List;

/** A language-model backend (Gemini, OpenRouter, ...). Implementations must never log prompt text. */
public interface AiProvider {

    /** Stable id used by the API and the UI: "gemini", "openrouter". */
    String id();

    /** Short human name shown in the UI. */
    String name();

    /** The underlying model identifier (informational). */
    String model();

    /** False when the provider has no credentials configured. */
    boolean isAvailable();

    /** Streams the answer as text chunks. Errors are signalled through the Flux. */
    Flux<String> stream(List<ChatTurn> turns);

    /** Blocking call for short outputs such as chat titles. */
    String complete(List<ChatTurn> turns);
}
