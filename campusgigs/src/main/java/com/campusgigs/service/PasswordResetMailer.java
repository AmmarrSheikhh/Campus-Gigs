package com.campusgigs.service;

public interface PasswordResetMailer {
    boolean isConfigured();

    /** Emails the complete, already-built reset URL to the recipient. */
    void sendResetLink(String recipient, String resetUrl);
}
