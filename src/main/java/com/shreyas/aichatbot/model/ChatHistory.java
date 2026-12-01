package com.shreyas.aichatbot.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "chat_history")
public class ChatHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String userMessage;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String aiResponse;

    @Column(nullable = false, length = 100)
    private String username;

    private LocalDateTime createdAt;

    /** Id of the model that produced the answer ("gemini" / "openrouter"). Null for older rows. */
    @Column(length = 30)
    private String model;

    @Column(length = 64, unique = true)
    private String requestId;

    @Enumerated(EnumType.STRING)
    @Column(length = 16)
    private State state;

    public enum State { PENDING, COMPLETED, FAILED, CANCELLED }

    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public State getState() { return state == null ? State.COMPLETED : state; }
    public void setState(State state) { this.state = state; }

    public ChatHistory() {
    }

    public ChatHistory(String sessionId,
                       String userMessage,
                       String aiResponse,
                       LocalDateTime createdAt,
                       String username) {

        this.sessionId = sessionId;
        this.userMessage = userMessage;
        this.aiResponse = aiResponse;
        this.createdAt = createdAt;
        this.username = username;
    }
    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public Long getId() {
        return id;
    }

    public String getUserMessage() {
        return userMessage;
    }

    public void setUserMessage(String userMessage) {
        this.userMessage = userMessage;
    }

    public String getAiResponse() {
        return aiResponse;
    }

    public void setAiResponse(String aiResponse) {
        this.aiResponse = aiResponse;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
    @Column(nullable = false)
    private String sessionId;

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }
}
