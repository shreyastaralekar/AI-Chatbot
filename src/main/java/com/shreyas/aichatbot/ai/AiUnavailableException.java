package com.shreyas.aichatbot.ai;

/** No provider could produce an answer. The message is for logs only - never shown to end users. */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message) {
        super(message);
    }

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
