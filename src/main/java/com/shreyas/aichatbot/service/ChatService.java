package com.shreyas.aichatbot.service;

import org.springframework.stereotype.Service;

@Service
public class ChatService {

    public String askAI(String message) {

        return switch (message.toLowerCase()) {

            case "hello" -> "Hello Shreyas! 👋";

            case "who are you" -> "I'm your Java AI Assistant.";

            case "java" -> "Java is an object-oriented programming language.";

            default -> "Sorry, I don't know that yet.";
        };
    }
}