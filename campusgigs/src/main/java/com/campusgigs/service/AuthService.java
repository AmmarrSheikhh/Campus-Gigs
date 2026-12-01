package com.campusgigs.service;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.dao.PasswordResetTokenRepository;
import com.campusgigs.model.User;
import com.campusgigs.model.UserFactory;
import com.campusgigs.util.PasswordEncoder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class AuthService {
    private static final Duration RESET_TOKEN_LIFETIME = Duration.ofMinutes(30);
    private static final Set<String> DEMO_ONLY_EMAILS = Set.of(
            "client@campusgigs.local", "freelancer@campusgigs.local");
    private final UserRepository users;
    private final PasswordResetTokenRepository resetTokens;
    private final PasswordEncoder passwordEncoder;
    private final UserFactory userFactory;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder,
                       PasswordResetTokenRepository resetTokens) {
        this.users = Objects.requireNonNull(users);
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder);
        this.resetTokens = Objects.requireNonNull(resetTokens);
        this.userFactory = new UserFactory(passwordEncoder);
    }

    public User register(String role, String name, String email, String password,
                         Map<String, String> profile) {
        validateName(name);
        validateEmail(email);
        String normalizedEmail = normalizeEmail(email);
        if (DEMO_ONLY_EMAILS.contains(normalizedEmail)) {
            throw new IllegalArgumentException("This demo account cannot be registered");
        }
        if (users.findByEmail(normalizedEmail) != null) {
            throw new IllegalArgumentException("An account with this email already exists");
        }
        User user = userFactory.create(role, name.trim(), email.trim().toLowerCase(Locale.ROOT),
                password, profile);
        users.save(user);
        return user;
    }

    public User login(String email, String password) {
        if (email == null || password == null) return null;
        String normalizedEmail = normalizeEmail(email);
        if (DEMO_ONLY_EMAILS.contains(normalizedEmail)) return null;
        User user = users.findByEmail(normalizedEmail);
        if (user == null || !user.isActive()
                || !passwordEncoder.verify(password, user.getPasswordHash())) return null;
        return user;
    }

    public Optional<ResetLink> requestPasswordReset(String email) {
        validateEmail(email);
        String normalizedEmail = normalizeEmail(email);
        if (DEMO_ONLY_EMAILS.contains(normalizedEmail)) return Optional.empty();
        User user = users.findByEmail(normalizedEmail);
        if (user == null || !user.isActive()) return Optional.empty();
        return Optional.of(issue(user));
    }

    /** An administrator creates a one-time reset link for a user (used when email isn't set up). */
    public ResetLink issueResetLink(int userId) {
        User user = users.findById(userId);
        if (user == null) throw new java.util.NoSuchElementException("User not found");
        if (!user.isActive()) throw new IllegalStateException("Reactivate this account before resetting its password");
        if (DEMO_ONLY_EMAILS.contains(normalizeEmail(user.getEmail()))) {
            throw new IllegalStateException("Demo accounts can't be reset");
        }
        return issue(user);
    }

    private ResetLink issue(User user) {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        resetTokens.replaceForUser(user.getUserId(), hashToken(token),
                Instant.now().plus(RESET_TOKEN_LIFETIME));
        return new ResetLink(user.getUserId(), user.getFullName(), user.getEmail(), token);
    }

    /**
     * Validates a self-service password change and hashes the new password. Empty when no active
     * account matches. The hash is computed either way so response time doesn't reveal whether
     * the email is registered.
     */
    public Optional<PasswordChange> preparePasswordChange(String email, String newPassword) {
        validateEmail(email);
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 8) {
            throw new IllegalArgumentException("Use a password with at least 8 characters");
        }
        if (newPassword.length() > 128) throw new IllegalArgumentException("Use at most 128 characters");
        String hash = passwordEncoder.hash(newPassword);
        String normalizedEmail = normalizeEmail(email);
        if (DEMO_ONLY_EMAILS.contains(normalizedEmail)) return Optional.empty();
        User user = users.findByEmail(normalizedEmail);
        if (user == null || !user.isActive()) return Optional.empty();
        return Optional.of(new PasswordChange(user.getUserId(), user.getFullName(), user.getEmail(), hash));
    }

    public record PasswordChange(int userId, String fullName, String email, String passwordHash) {}

    public static long resetLinkMinutes() {
        return RESET_TOKEN_LIFETIME.toMinutes();
    }

    public void completePasswordReset(String token, String newPassword) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw new IllegalArgumentException("This password reset link is invalid or expired");
        }
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 8) {
            throw new IllegalArgumentException("Use a password with at least 8 characters");
        }
        if (!resetTokens.consume(hashToken(token), Instant.now(),
                passwordEncoder.hash(newPassword))) {
            throw new IllegalArgumentException("This password reset link is invalid or expired");
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Full name is required");
    }

    private void validateEmail(String email) {
        if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email");
        }
    }

    public record ResetLink(int userId, String fullName, String email, String token) {}
}
