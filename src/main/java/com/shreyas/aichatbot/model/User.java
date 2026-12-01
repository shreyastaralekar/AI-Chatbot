package com.shreyas.aichatbot.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String username;

    @Column(nullable = false, length = 255)
    private String password;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(nullable = false, length = 150)
    private String name;

    /** E.164 formatted mobile number, e.g. +919876543210. Nullable for accounts created before this field existed. */
    @Column(length = 20)
    private String mobile;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // ---- login throttling (nullable so existing rows keep working) ----
    @Column(name = "failed_login_attempts")
    private Integer failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    // ---- password-reset throttling ----
    @Column(name = "reset_attempts")
    private Integer resetAttempts = 0;

    @Column(name = "reset_locked_until")
    private LocalDateTime resetLockedUntil;

    public User() {
    }

    public User(String username, String password, String email, String name, LocalDateTime createdAt) {
        this.username = username;
        this.password = password;
        this.email = email;
        this.name = name;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public int getFailedLoginAttempts() { return failedLoginAttempts == null ? 0 : failedLoginAttempts; }
    public void setFailedLoginAttempts(int value) { this.failedLoginAttempts = value; }

    public LocalDateTime getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(LocalDateTime lockedUntil) { this.lockedUntil = lockedUntil; }

    public int getResetAttempts() { return resetAttempts == null ? 0 : resetAttempts; }
    public void setResetAttempts(int value) { this.resetAttempts = value; }

    public LocalDateTime getResetLockedUntil() { return resetLockedUntil; }
    public void setResetLockedUntil(LocalDateTime resetLockedUntil) { this.resetLockedUntil = resetLockedUntil; }
}
