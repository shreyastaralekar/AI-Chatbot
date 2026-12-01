package com.shreyas.aichatbot.dto;

import java.time.LocalDateTime;

public class ChatSessionDTO {

    private String sessionId;
    private String title;
    private boolean pinned;
    private LocalDateTime createdAt;

    public ChatSessionDTO() {
    }

    public ChatSessionDTO(
            String sessionId,
            String title,
            boolean pinned,
            LocalDateTime createdAt) {
        this.sessionId = sessionId;
        this.title = title;
        this.pinned = pinned;
        this.createdAt = createdAt;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
