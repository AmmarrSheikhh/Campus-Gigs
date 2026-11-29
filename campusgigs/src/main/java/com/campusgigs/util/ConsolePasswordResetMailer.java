package com.campusgigs.util;

import com.campusgigs.service.PasswordResetMailer;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Local-development fallback used when SMTP is not configured: instead of emailing the
 * reset link it prints it to the server console. Never used for a non-localhost public URL.
 */
public final class ConsolePasswordResetMailer implements PasswordResetMailer {
    private static final Logger LOGGER = LoggerFactory.getLogger(ConsolePasswordResetMailer.class);
    private final String publicUrl;

    public ConsolePasswordResetMailer(String publicUrl) {
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @Override
    public boolean isConfigured() {
        return true;
    }

    @Override
    public void sendResetLink(String recipient, String token) {
        String resetUrl = publicUrl + "/reset-password.html?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);
        LOGGER.warn("SMTP is not configured (local dev). Password reset link for {}: {}",
                recipient, resetUrl);
    }
}
