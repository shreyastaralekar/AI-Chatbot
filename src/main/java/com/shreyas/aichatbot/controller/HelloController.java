package com.shreyas.aichatbot.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
public class HelloController {

    @GetMapping("/api/hello")
    public Map<String, String> hello() {

        Map<String, String> response = new HashMap<>();

        response.put("message", "Hello, AI World!");
        response.put("status", "success");
        response.put("author", "Shreyas");

        return response;
    }
}