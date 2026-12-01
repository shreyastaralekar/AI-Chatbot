
    package com.shreyas.aichatbot.model;

    import jakarta.persistence.Column;
    import jakarta.persistence.Entity;
    import jakarta.persistence.Id;
    import jakarta.persistence.Table;

    import java.time.LocalDateTime;

    @Entity
    @Table(name = "chat_sessions")
    public class ChatSession {

        @Id
        @Column(name = "session_id", nullable = false, length = 255)
        private String sessionId;

        @Column(name = "user_id", nullable = false)
        private Long userId;

        @Column(name = "title", length = 255)
        private String title;

        @Column(name = "created_at")
        private LocalDateTime createdAt;

        @Column(name = "username", nullable = false, length = 100)
        private String username;

        @Column(name = "pinned", nullable = false)
        private boolean pinned = false;

        // Required by JPA
        public ChatSession() {
        }

        // Constructor requires userId
        public ChatSession(
                String sessionId,
                String title,
                LocalDateTime createdAt,
                String username,
                Long userId) {

            this.sessionId = sessionId;
            this.title = title;
            this.createdAt = createdAt;
            this.username = username;
            this.userId = userId;
        }

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public LocalDateTime getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(LocalDateTime createdAt) {
            this.createdAt = createdAt;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public boolean isPinned() {
            return pinned;
        }

        public void setPinned(boolean pinned) {
            this.pinned = pinned;
        }

        @Override
        public String toString() {
            return "ChatSession{" +
                    "sessionId='" + sessionId + '\'' +
                    ", userId=" + userId +
                    ", title='" + title + '\'' +
                    ", username='" + username + '\'' +
                    ", createdAt=" + createdAt +
                    ", pinned=" + pinned +
                    '}';
        }
    }
