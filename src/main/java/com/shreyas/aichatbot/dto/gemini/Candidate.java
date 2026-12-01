package com.shreyas.aichatbot.dto.gemini;

public class Candidate {

    private ResponseContent content;

    public Candidate() {
    }

    public ResponseContent getContent() {
        return content;
    }

    public void setContent(ResponseContent content) {
        this.content = content;
    }
}