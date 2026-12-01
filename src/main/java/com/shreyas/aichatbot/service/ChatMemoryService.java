package com.shreyas.aichatbot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChatMemoryService {

    private final List<String> history = new ArrayList<>();

    public void addUserMessage(String message) {
        history.add("User: " + message);
    }

    public void addAssistantMessage(String message) {
        history.add("Assistant: " + message);
    }

    public String getConversation() {
        return String.join("\n", history);
    }

    public void clearMemory() {
        history.clear();
    }
}