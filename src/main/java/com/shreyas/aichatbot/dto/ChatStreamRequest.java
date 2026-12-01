package com.shreyas.aichatbot.dto;

/** Body of POST /ai/chat/stream. The message travels in the body (not the URL) so it never ends up in access logs. */
public class ChatStreamRequest {

    private String message;
    private String sessionId;
    private boolean regenerate;
    private String model;
    private String requestId;
    private Long turnId;

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public Long getTurnId() { return turnId; }
    public void setTurnId(Long turnId) { this.turnId = turnId; }

    public ChatStreamRequest() {
    }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public boolean isRegenerate() { return regenerate; }
    public void setRegenerate(boolean regenerate) { this.regenerate = regenerate; }

    /** "auto", "gemini" or "openrouter"; null means auto. */
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
}
