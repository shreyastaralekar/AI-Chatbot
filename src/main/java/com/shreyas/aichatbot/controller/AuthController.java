package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.auth.AuthService;
import com.shreyas.aichatbot.auth.SecurityQuestions;
import com.shreyas.aichatbot.dto.SignupRequest;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Public (not-logged-in) authentication endpoints: sign-up and the forgot-password flow. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    private final boolean legacyRecoveryEnabled;

    public AuthController(AuthService authService,
                          @Value("${app.security.legacy-recovery-enabled:false}") boolean legacyRecoveryEnabled) {
        this.authService = authService;
        this.legacyRecoveryEnabled = legacyRecoveryEnabled;
    }

    @GetMapping("/security-questions")
    public List<SecurityQuestions.Question> securityQuestions() {
        return SecurityQuestions.all();
    }

    @GetMapping("/username-available")
    public Map<String, Object> usernameAvailable(@RequestParam("username") String username) {
        AuthService.UsernameStatus status = authService.checkUsername(username);
        return Map.of("available", status.available(), "message", status.message());
    }

    @PostMapping("/signup")
    public ResponseEntity<Map<String, String>> signup(@RequestBody SignupRequest request) {
        authService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Account created. You can sign in now."));
    }

    // ---- Forgot password: 1) get a random question  2) answer it  3) set a new password ----

    @PostMapping("/forgot/start")
    public Map<String, String> forgotStart(@RequestBody Map<String, String> body) {
        requireRecoveryEnabled();
        AuthService.Challenge challenge = authService.startReset(body.get("identifier"));
        return Map.of("challenge", challenge.challenge(), "question", challenge.question());
    }

    @PostMapping("/forgot/verify")
    public Map<String, String> forgotVerify(@RequestBody Map<String, String> body) {
        requireRecoveryEnabled();
        String resetToken = authService.verifyAnswer(body.get("challenge"), body.get("answer"));
        return Map.of("resetToken", resetToken);
    }

    @PostMapping("/forgot/reset")
    public Map<String, String> forgotReset(@RequestBody Map<String, String> body) {
        requireRecoveryEnabled();
        authService.resetPassword(body.get("resetToken"), body.get("newPassword"), body.get("confirmPassword"));
        return Map.of("message", "Your password has been reset. You can sign in with the new password.");
    }

    private void requireRecoveryEnabled() {
        if (!legacyRecoveryEnabled) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Password recovery is unavailable");
        }
    }
}
