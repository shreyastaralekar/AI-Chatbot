package com.shreyas.aichatbot.repository;

import com.shreyas.aichatbot.model.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {

    // Find a session by its ID
    Optional<ChatSession> findBySessionId(String sessionId);

    Optional<ChatSession> findBySessionIdAndUsername(String sessionId, String username);

    // Load sessions: pinned chats first, then newest chats
    List<ChatSession> findAllByUsernameOrderByPinnedDescCreatedAtDesc(String username);

    long countBySessionIdAndUsername(String sessionId, String username);

    void deleteBySessionIdAndUsername(String sessionId, String username);


    /** Privacy: remove all of a user's conversations. */
    void deleteByUsername(String username);

    /** Retention: drop old conversations that no longer contain any message. */
    @Modifying
    @Query("delete from ChatSession s where s.createdAt < :cutoff "
            + "and not exists (select 1 from ChatHistory h where h.sessionId = s.sessionId)")
    int deleteEmptySessionsOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
