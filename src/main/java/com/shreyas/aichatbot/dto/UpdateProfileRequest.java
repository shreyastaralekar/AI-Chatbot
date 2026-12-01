package com.shreyas.aichatbot.dto;

import java.util.List;

public class UpdateProfileRequest {

    private String name;
    private String currentPassword;
    private String newPassword;
    private String confirmPassword;
    private List<SecurityAnswerInput> securityAnswers;

    public UpdateProfileRequest() {
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getCurrentPassword() { return currentPassword; }
    public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }

    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    public List<SecurityAnswerInput> getSecurityAnswers() { return securityAnswers; }
    public void setSecurityAnswers(List<SecurityAnswerInput> securityAnswers) { this.securityAnswers = securityAnswers; }
}
