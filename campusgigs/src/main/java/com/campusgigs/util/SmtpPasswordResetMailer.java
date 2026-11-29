package com.campusgigs.util;

import com.campusgigs.service.PasswordResetMailer;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Map;

public final class SmtpPasswordResetMailer implements PasswordResetMailer {
    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String fromAddress;
    private final String publicUrl;
    private final boolean useSsl;

    private SmtpPasswordResetMailer(Map<String, String> environment) {
        host = environment.getOrDefault("CAMPUS_GIGS_SMTP_HOST", "").trim();
        username = environment.getOrDefault("CAMPUS_GIGS_SMTP_USERNAME", "").trim();
        password = environment.getOrDefault("CAMPUS_GIGS_SMTP_PASSWORD", "");
        fromAddress = environment.getOrDefault("CAMPUS_GIGS_SMTP_FROM", "").trim();
        publicUrl = environment.getOrDefault(
                "CAMPUS_GIGS_PUBLIC_URL", "http://localhost:7070").replaceAll("/+$", "");
        useSsl = Boolean.parseBoolean(environment.getOrDefault(
                "CAMPUS_GIGS_SMTP_SSL", "false"));
        try {
            port = Integer.parseInt(environment.getOrDefault(
                    "CAMPUS_GIGS_SMTP_PORT", "587"));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("CAMPUS_GIGS_SMTP_PORT must be a number", ex);
        }
    }

    public static SmtpPasswordResetMailer fromEnvironment() {
        return new SmtpPasswordResetMailer(System.getenv());
    }

    /**
     * Uses SMTP when configured. When it is not, and the app runs on localhost, falls back to
     * printing reset links to the console so the feature works during local development.
     */
    public static PasswordResetMailer fromEnvironmentWithLocalFallback() {
        SmtpPasswordResetMailer smtp = fromEnvironment();
        if (smtp.isConfigured()) return smtp;
        boolean local = smtp.publicUrl.matches("^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?$");
        return local ? new ConsolePasswordResetMailer(smtp.publicUrl) : smtp;
    }

    @Override
    public boolean isConfigured() {
        return !host.isBlank() && port > 0 && !username.isBlank()
                && !password.isBlank() && !fromAddress.isBlank();
    }

    @Override
    public void sendResetLink(String recipient, String token) {
        if (!isConfigured()) {
            throw new IllegalStateException("Password reset email is not configured");
        }

        Properties properties = new Properties();
        properties.put("mail.smtp.host", host);
        properties.put("mail.smtp.port", Integer.toString(port));
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.ssl.enable", Boolean.toString(useSsl));
        properties.put("mail.smtp.starttls.enable", Boolean.toString(!useSsl));
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");
        Authenticator authenticator = new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        };

        String resetUrl = publicUrl + "/reset-password.html?token="
                + URLEncoder.encode(token, StandardCharsets.UTF_8);
        try {
            Session session = Session.getInstance(properties, authenticator);
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromAddress));
            message.setRecipients(Message.RecipientType.TO,
                    InternetAddress.parse(recipient, false));
            message.setSubject("Reset your Campus Gigs password", StandardCharsets.UTF_8.name());
            message.setText("A password reset was requested for your Campus Gigs account.\n\n"
                    + "Use this link within 30 minutes:\n" + resetUrl + "\n\n"
                    + "If you did not request this, you can ignore this email.",
                    StandardCharsets.UTF_8.name());
            Transport.send(message);
        } catch (MessagingException ex) {
            throw new IllegalStateException("Unable to send password reset email", ex);
        }
    }
}
