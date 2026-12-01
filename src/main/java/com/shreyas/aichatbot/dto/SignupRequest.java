package com.shreyas.aichatbot.dto;

import java.util.List;

public class SignupRequest {

    private String name;
    private String email;
    private String username;
    private String mobile;
    private String password;
    private String confirmPassword;
    private List<SecurityAnswerInput> securityAnswers;

    public SignupRequest() {
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    public List<SecurityAnswerInput> getSecurityAnswers() { return securityAnswers; }
    public void setSecurityAnswers(List<SecurityAnswerInput> securityAnswers) { this.securityAnswers = securityAnswers; }
}
