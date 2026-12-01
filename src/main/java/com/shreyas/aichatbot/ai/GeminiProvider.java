package com.shreyas.aichatbot.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.List;

/** Google Gemini through Spring AI. */
@Component
public class GeminiProvider implements AiProvider {

    private final ChatClient client;
    private final String model;
    private final boolean configured;

    public GeminiProvider(ChatClient client,
                          @Value("${spring.ai.google.genai.api-key:}") String apiKey,
                          @Value("${spring.ai.google.genai.chat.options.model:gemini}") String model) {
        this.client = client;
        this.configured = !apiKey.isBlank() && !apiKey.contains("${");
        this.model = model;
    }

    @Override
    public String id() {
        return "gemini";
    }

    @Override
    public String name() {
        return "Gemini";
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public boolean isAvailable() {
        return configured;
    }

    @Override
    public Flux<String> stream(List<ChatTurn> turns) {
        return client.prompt(toPrompt(turns)).stream().content();
    }

    @Override
    public String complete(List<ChatTurn> turns) {
        return client.prompt(toPrompt(turns)).call().content();
    }

    private static Prompt toPrompt(List<ChatTurn> turns) {
        List<Message> messages = turns.stream().<Message>map(turn -> switch (turn.role()) {
            case "system" -> new SystemMessage(turn.content());
            case "assistant" -> new AssistantMessage(turn.content());
            default -> new UserMessage(turn.content());
        }).toList();
        return new Prompt(messages);
    }
}
