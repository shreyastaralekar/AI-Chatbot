package com.shreyas.aichatbot.auth;

import com.shreyas.aichatbot.model.User;
import com.shreyas.aichatbot.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

/** Locks an account for 15 minutes after 5 consecutive wrong passwords. */
@Service
public class LoginAttemptService {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(15);

    private final UserRepository userRepository;

    public LoginAttemptService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public boolean isLocked(User user) {
        return user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now());
    }

    @Transactional
    public void recordFailure(String identifier) {
        if (identifier == null || identifier.isBlank()) return;
        String id = identifier.trim();
        userRepository.findByUsernameIgnoreCase(id)
                .or(() -> userRepository.findByEmailIgnoreCase(id))
                .ifPresent(user -> {
                    int attempts = user.getFailedLoginAttempts() + 1;
                    if (attempts >= MAX_ATTEMPTS) {
                        user.setFailedLoginAttempts(0);
                        user.setLockedUntil(LocalDateTime.now().plus(LOCK_DURATION));
                    } else {
                        user.setFailedLoginAttempts(attempts);
                    }
                    userRepository.save(user);
                });
    }

    @Transactional
    public void recordSuccess(String username) {
        if (username == null) return;
        userRepository.findByUsernameIgnoreCase(username).ifPresent(user -> {
            if (user.getFailedLoginAttempts() != 0 || user.getLockedUntil() != null) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(null);
                userRepository.save(user);
            }
        });
    }
}
