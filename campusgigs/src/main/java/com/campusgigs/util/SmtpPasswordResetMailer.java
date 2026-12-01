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
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

/**
 * Sends reset links over SMTP. Configure CAMPUS_GIGS_SMTP_HOST, _PORT, _USERNAME, _PASSWORD and
 * optionally _FROM (defaults to the username) and _SSL (defaults to true for port 465).
 */
public final class SmtpPasswordResetMailer implements PasswordResetMailer {
    private final String host;
    private final int port;
    private final String username;
    private final String password;
    private final String fromAddress;
    private final boolean useSsl;

    SmtpPasswordResetMailer(Map<String, String> environment) {
        host = environment.getOrDefault("CAMPUS_GIGS_SMTP_HOST", "").trim();
        username = environment.getOrDefault("CAMPUS_GIGS_SMTP_USERNAME", "").trim();
        password = environment.getOrDefault("CAMPUS_GIGS_SMTP_PASSWORD", "");
        String from = environment.getOrDefault("CAMPUS_GIGS_SMTP_FROM", "").trim();
        fromAddress = from.isEmpty() ? username : from;
        try {
            port = Integer.parseInt(environment.getOrDefault("CAMPUS_GIGS_SMTP_PORT", "587").trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("CAMPUS_GIGS_SMTP_PORT must be a number", ex);
        }
        String ssl = environment.get("CAMPUS_GIGS_SMTP_SSL");
        // Port 465 is implicit TLS (e.g. Gmail); 587 uses STARTTLS.
        useSsl = ssl == null || ssl.isBlank() ? port == 465 : Boolean.parseBoolean(ssl.trim());
    }

    public static SmtpPasswordResetMailer fromEnvironment() {
        return new SmtpPasswordResetMailer(System.getenv());
    }

    @Override
    public boolean isConfigured() {
        return !host.isBlank() && port > 0 && !username.isBlank()
                && !password.isBlank() && !fromAddress.isBlank();
    }

    @Override
    public void sendResetLink(String recipient, String resetUrl) {
        if (!isConfigured()) {
            throw new IllegalStateException("Password reset email is not configured");
        }

        Properties properties = new Properties();
        properties.put("mail.smtp.host", host);
        properties.put("mail.smtp.port", Integer.toString(port));
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.ssl.enable", Boolean.toString(useSsl));
        properties.put("mail.smtp.starttls.enable", Boolean.toString(!useSsl));
        properties.put("mail.smtp.starttls.required", Boolean.toString(!useSsl));
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");
        Authenticator authenticator = new Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(username, password);
            }
        };
        try {
            Session session = Session.getInstance(properties, authenticator);
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(fromAddress, "Campus Gigs", StandardCharsets.UTF_8.name()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient, false));
            message.setSubject("Reset your Campus Gigs password", StandardCharsets.UTF_8.name());
            message.setText("A password reset was requested for your Campus Gigs account.\n\n"
                    + "Use this link within 30 minutes:\n" + resetUrl + "\n\n"
                    + "If you did not request this, you can ignore this email. Your password stays the same.",
                    StandardCharsets.UTF_8.name());
            Transport.send(message);
        } catch (MessagingException | java.io.UnsupportedEncodingException ex) {
            throw new IllegalStateException("Unable to send password reset email", ex);
        }
    }
}
