package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.auth.AuthService;
import com.shreyas.aichatbot.dto.UpdateProfileRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.Map;

/** Endpoints for the signed-in user. */
@RestController
@RequestMapping("/api/auth")
public class UserProfileController {

    private final AuthService authService;

    public UserProfileController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/user")
    public ResponseEntity<Map<String, Object>> currentUser(Principal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(authService.profileOf(principal.getName()));
    }

    @PostMapping("/profile")
    public ResponseEntity<Map<String, String>> updateProfile(Principal principal,
                                                             @RequestBody UpdateProfileRequest request) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authService.updateProfile(principal.getName(), request);
        return ResponseEntity.ok(Map.of("message", "Profile updated successfully."));
    }

    @PostMapping("/profile/security-questions")
    public ResponseEntity<Map<String, String>> updateSecurityQuestions(Principal principal,
                                                                       @RequestBody UpdateProfileRequest request) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        authService.replaceSecurityQuestions(principal.getName(), request.getCurrentPassword(), request.getSecurityAnswers());
        return ResponseEntity.ok(Map.of("message", "Security questions saved."));
    }
}
