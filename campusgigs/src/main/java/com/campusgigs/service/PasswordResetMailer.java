package com.campusgigs.service;

public interface PasswordResetMailer {
    boolean isConfigured();
    void sendResetLink(String recipient, String token);
}
