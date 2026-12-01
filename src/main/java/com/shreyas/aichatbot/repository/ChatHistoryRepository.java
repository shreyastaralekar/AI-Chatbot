package com.shreyas.aichatbot.repository;

import com.shreyas.aichatbot.model.ChatHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ChatHistoryRepository extends JpaRepository<ChatHistory, Long> {

    /**
     * Last 10 chats of a session
     * Used for AI memory.
     */
    @org.springframework.data.jpa.repository.Query("""
            select h from ChatHistory h where h.sessionId = :sessionId and h.username = :username
            and (h.state is null or h.state = com.shreyas.aichatbot.model.ChatHistory.State.COMPLETED)
            and (:beforeId is null or h.id < :beforeId)
            order by h.id desc
            """)
    List<ChatHistory> findCompletedContext(
            @org.springframework.data.repository.query.Param("sessionId") String sessionId,
            @org.springframework.data.repository.query.Param("username") String username,
            @org.springframework.data.repository.query.Param("beforeId") Long beforeId,
            org.springframework.data.domain.Pageable limit);

    java.util.Optional<ChatHistory> findByRequestIdAndSessionIdAndUsername(String requestId, String sessionId, String username);

    java.util.Optional<ChatHistory> findByIdAndSessionIdAndUsername(Long id, String sessionId, String username);

    /**
     * Complete conversation
     * Used when opening an old chat.
     */
    List<ChatHistory> findBySessionIdAndUsernameOrderByIdAsc(String sessionId, String username);

    /**
     * Delete a conversation.
     */
    void deleteBySessionIdAndUsername(String sessionId, String username);

    /**
     * Count messages in a conversation.
     */
    long countBySessionIdAndUsername(String sessionId, String username);

    /**
     * Find all history for a user.
     */
    List<ChatHistory> findByUsernameOrderByCreatedAtDesc(String username);


    /** Privacy: remove everything a user has written. */
    void deleteByUsername(String username);

    /** Privacy: retention clean-up. */
    void deleteByCreatedAtBefore(LocalDateTime cutoff);
}
