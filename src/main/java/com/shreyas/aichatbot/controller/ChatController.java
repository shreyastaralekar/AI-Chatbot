package com.shreyas.aichatbot.controller;

import com.shreyas.aichatbot.dto.ChatRequest;
import com.shreyas.aichatbot.dto.ChatResponse;
import com.shreyas.aichatbot.service.ChatService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ChatResponse chat(@RequestBody ChatRequest request) {

        String reply = chatService.askAI(request.getMessage());

        return new ChatResponse(reply);
    }
}