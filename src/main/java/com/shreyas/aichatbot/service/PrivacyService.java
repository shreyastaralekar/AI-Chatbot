package com.shreyas.aichatbot.service;

import com.shreyas.aichatbot.auth.ValidationException;
import com.shreyas.aichatbot.model.ChatHistory;
import com.shreyas.aichatbot.model.ChatSession;
import com.shreyas.aichatbot.model.User;
import com.shreyas.aichatbot.repository.ChatHistoryRepository;
import com.shreyas.aichatbot.repository.ChatSessionRepository;
import com.shreyas.aichatbot.repository.SecurityAnswerRepository;
import com.shreyas.aichatbot.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything a user needs to control their own data: export, delete chats, delete account, retention. */
@Service
public class PrivacyService {

    private static final Logger log = LoggerFactory.getLogger(PrivacyService.class);

    private final UserRepository userRepository;
    private final SecurityAnswerRepository answerRepository;
    private final ChatHistoryRepository historyRepository;
    private final ChatSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;

    public PrivacyService(UserRepository userRepository,
                          SecurityAnswerRepository answerRepository,
                          ChatHistoryRepository historyRepository,
                          ChatSessionRepository sessionRepository,
                          PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.answerRepository = answerRepository;
        this.historyRepository = historyRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** A readable copy of everything stored about the user. Password and answer hashes are never included. */
    @Transactional(readOnly = true)
    public Map<String, Object> export(String username) {
        User user = requireUser(username);

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("username", user.getUsername());
        profile.put("name", user.getName());
        profile.put("email", user.getEmail());
        profile.put("mobile", user.getMobile());
        profile.put("accountCreatedAt", user.getCreatedAt());
        profile.put("securityQuestionsSet", !answerRepository.findByUserId(user.getId()).isEmpty());

        List<Map<String, Object>> conversations = new ArrayList<>();
        for (ChatSession session : sessionRepository.findAllByUsernameOrderByPinnedDescCreatedAtDesc(user.getUsername())) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("title", session.getTitle());
            entry.put("pinned", session.isPinned());
            entry.put("createdAt", session.getCreatedAt());

            List<Map<String, Object>> messages = new ArrayList<>();
            for (ChatHistory chat : historyRepository
                    .findBySessionIdAndUsernameOrderByIdAsc(session.getSessionId(), user.getUsername())) {
                Map<String, Object> message = new LinkedHashMap<>();
                message.put("you", chat.getUserMessage());
                message.put("assistant", chat.getAiResponse());
                message.put("model", chat.getModel());
                message.put("at", chat.getCreatedAt());
                messages.add(message);
            }
            entry.put("messages", messages);
            conversations.add(entry);
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("exportedAt", LocalDateTime.now());
        body.put("profile", profile);
        body.put("conversations", conversations);
        return body;
    }

    @Transactional
    public void deleteAllChats(String username) {
        userRepository.lockByUsername(username)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.UNAUTHORIZED));
        historyRepository.deleteByUsername(username);
        sessionRepository.deleteByUsername(username);
    }

    /** Permanently removes the account, its security answers and every chat. Needs the current password. */
    @Transactional
    public void deleteAccount(String username, String currentPassword) {
        User user = requireUser(username);
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new ValidationException("currentPassword", "Password is incorrect.");
        }
        deleteAllChats(user.getUsername());
        answerRepository.deleteByUserId(user.getId());
        userRepository.delete(user);
        log.info("An account was deleted at the owner's request");
    }

    /** Retention: removes messages older than the given number of days (and conversations left empty). */
    @Transactional
    public int purgeOlderThan(int days) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);
        historyRepository.deleteByCreatedAtBefore(cutoff);
        return sessionRepository.deleteEmptySessionsOlderThan(cutoff);
    }

    private User requireUser(String username) {
        return userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new IllegalStateException("User not found"));
    }
}
