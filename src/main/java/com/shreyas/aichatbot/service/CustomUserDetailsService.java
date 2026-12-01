package com.shreyas.aichatbot.service;

import com.shreyas.aichatbot.auth.LoginAttemptService;
import com.shreyas.aichatbot.model.User;
import com.shreyas.aichatbot.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/** Loads users by username OR email (case-insensitive), like GitHub's login box. */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final LoginAttemptService loginAttempts;

    public CustomUserDetailsService(UserRepository userRepository, LoginAttemptService loginAttempts) {
        this.userRepository = userRepository;
        this.loginAttempts = loginAttempts;
    }

    @Override
    public UserDetails loadUserByUsername(String input) {
        String identifier = input == null ? "" : input.trim();
        User user = userRepository.findByUsernameIgnoreCase(identifier)
                .or(() -> userRepository.findByEmailIgnoreCase(identifier))
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        return new org.springframework.security.core.userdetails.User(
                user.getUsername(),
                user.getPassword(),
                true, true, true,
                !loginAttempts.isLocked(user),
                List.of(new SimpleGrantedAuthority("ROLE_USER"))
        );
    }
}
