package com.shreyas.aichatbot.dto;

public class SecurityAnswerInput {

    private String questionKey;
    private String answer;

    public SecurityAnswerInput() {
    }

    public String getQuestionKey() { return questionKey; }
    public void setQuestionKey(String questionKey) { this.questionKey = questionKey; }

    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
}
