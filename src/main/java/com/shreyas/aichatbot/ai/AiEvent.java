package com.shreyas.aichatbot.ai;

/** What the router emits while an answer is being produced. */
public sealed interface AiEvent permits AiEvent.Model, AiEvent.Text {

    /**
     * Sent once, right before the first text of the provider that actually answers.
     *
     * @param fallbackFrom display name of the provider that failed first, or null if none failed
     */
    record Model(String id, String name, String fallbackFrom) implements AiEvent {
    }

    record Text(String text) implements AiEvent {
    }
}
