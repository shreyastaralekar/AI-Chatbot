package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.service.PrivacyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.Map;

/** Privacy controls for the signed-in user. */
@RestController
@RequestMapping("/api/privacy")
public class PrivacyController {

    private final PrivacyService privacyService;

    public PrivacyController(PrivacyService privacyService) {
        this.privacyService = privacyService;
    }

    @GetMapping("/export")
    public ResponseEntity<Map<String, Object>> export(Principal principal) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("ai-mentor-my-data.json", StandardCharsets.UTF_8).build().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(privacyService.export(principal.getName()));
    }

    @DeleteMapping("/chats")
    public Map<String, String> deleteAllChats(Principal principal) {
        privacyService.deleteAllChats(principal.getName());
        return Map.of("message", "All your chats were deleted.");
    }

    @PostMapping("/delete-account")
    public Map<String, String> deleteAccount(Principal principal,
                                             @RequestBody Map<String, String> body,
                                             HttpServletRequest request,
                                             HttpServletResponse response) {
        privacyService.deleteAccount(principal.getName(), body.get("currentPassword"));
        new SecurityContextLogoutHandler().logout(request, response, SecurityContextHolder.getContext().getAuthentication());
        return Map.of("message", "Your account and all your data were deleted.");
    }
}
