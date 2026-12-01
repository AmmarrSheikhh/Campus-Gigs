package com.campusgigs.service;

import com.campusgigs.dao.PasswordRequestRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.PasswordChangeRequest;
import java.time.LocalDateTime;
import com.campusgigs.model.User;
import com.campusgigs.service.AuthService.ResetLink;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * "Forgot password" delivery.
 *
 * <p>Email is used when SMTP is configured and the site's public URL is known. The link is never
 * built from the request's Host header on a public site, because a forged Host would email the
 * victim a link to an attacker's site (password-reset poisoning). When email can't be sent, every
 * active administrator is notified and can create a one-time link from the Users screen.
 *
 * <p>The reply is the same whether or not the email belongs to an account.
 */
public class PasswordResetService {
    public enum Delivery { EMAIL, ADMIN }
    public record RequestResult(Delivery delivery, String message) {}
    public record AdminLink(String url, String email, String fullName, long minutes) {}

    private static final Logger LOGGER = LoggerFactory.getLogger(PasswordResetService.class);
    private static final Duration EMAIL_COOLDOWN = Duration.ofMinutes(1);
    private static final Duration ADMIN_COOLDOWN = Duration.ofMinutes(10);

    private final AuthService auth;
    private final PasswordResetMailer mailer;
    private final UserRepository users;
    private final NotificationService notifications;
    private final String publicUrl;
    private final Executor mailQueue;
    private final PasswordRequestRepository requests;
    private final Map<String, Instant> recent = new ConcurrentHashMap<>();

    /** publicUrl: CAMPUS_GIGS_PUBLIC_URL, or null/blank when not configured. */
    public PasswordResetService(AuthService auth, PasswordResetMailer mailer, UserRepository users,
                                NotificationService notifications, String publicUrl, Executor mailQueue) {
        this(auth, mailer, users, notifications, publicUrl, mailQueue, null);
    }

    public PasswordResetService(AuthService auth, PasswordResetMailer mailer, UserRepository users,
                                NotificationService notifications, String publicUrl, Executor mailQueue,
                                PasswordRequestRepository requests) {
        this.requests = requests;
        this.auth = Objects.requireNonNull(auth);
        this.mailer = Objects.requireNonNull(mailer);
        this.users = Objects.requireNonNull(users);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
        this.publicUrl = publicUrl == null || publicUrl.isBlank() ? null : publicUrl.trim().replaceAll("/+$", "");
        this.mailQueue = Objects.requireNonNull(mailQueue);
    }

    /** True when reset emails can be sent safely for a request arriving at requestBaseUrl. */
    public boolean emailReady(String requestBaseUrl) {
        return mailer.isConfigured() && (publicUrl != null || isLocal(requestBaseUrl));
    }

    public RequestResult request(String email, String requestBaseUrl) {
        boolean byEmail = emailReady(requestBaseUrl);
        String key = (email == null ? "" : email.trim().toLowerCase(Locale.ROOT)) + (byEmail ? "|e" : "|a");
        Instant last = recent.get(key);
        Duration cooldown = byEmail ? EMAIL_COOLDOWN : ADMIN_COOLDOWN;
        boolean throttled = last != null && last.plus(cooldown).isAfter(Instant.now());
        if (!throttled) {
            // Throws IllegalArgumentException for a malformed email; otherwise empty for unknown accounts.
            auth.requestPasswordReset(email).ifPresent(link -> {
                recent.put(key, Instant.now());
                String url = resetUrl(base(requestBaseUrl), link.token());
                if (isLocal(base(requestBaseUrl))) {
                    LOGGER.warn("Local development password reset link for {}: {}", link.email(), url);
                }
                if (byEmail) {
                    mailQueue.execute(() -> {
                        try {
                            mailer.sendResetLink(link.email(), url);
                        } catch (RuntimeException ex) {
                            LOGGER.error("Unable to deliver the password reset email", ex);
                        }
                    });
                } else {
                    notifyAdmins(link);
                }
            });
        } else if (email == null || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("Enter a valid email");
        }
        long minutes = AuthService.resetLinkMinutes();
        return byEmail
                ? new RequestResult(Delivery.EMAIL, "If an account uses that email, a reset link is on its way. "
                        + "Check your inbox and spam folder. The link works for " + minutes + " minutes.")
                : new RequestResult(Delivery.ADMIN, "Reset emails aren't set up on this site yet, so if an account "
                        + "uses that email, an administrator has been asked to send you a reset link. "
                        + "You can also contact your campus admin directly.");
    }

    /* ---------- Admin-approved password change (used when reset emails can't be sent) ---------- */

    public static final Duration APPROVAL_WINDOW = Duration.ofDays(7);
    private static final Duration APPROVAL_COOLDOWN = Duration.ofMinutes(2);

    /** EMAIL: the forgot-password form sends a link. ADMIN: it asks for a new password for an admin to approve. */
    public String mode(String requestBaseUrl) {
        return emailReady(requestBaseUrl) ? "EMAIL" : "ADMIN";
    }

    public RequestResult requestApproval(String email, String newPassword, String note, String requestBaseUrl) {
        if (emailReady(requestBaseUrl)) {
            throw new IllegalStateException("This site resets passwords by email. Use \"Send reset link\" instead.");
        }
        PasswordRequestRepository repo = requireRequests();
        String text = note == null || note.isBlank() ? null : note.trim();
        if (text != null && text.length() > 300) throw new IllegalArgumentException("Keep the note under 300 characters");
        // Always validates and hashes, so the reply and timing are the same for unknown emails.
        var change = auth.preparePasswordChange(email, newPassword);
        String key = email.trim().toLowerCase(Locale.ROOT) + "|p";
        Instant last = recent.get(key);
        boolean throttled = last != null && last.plus(APPROVAL_COOLDOWN).isAfter(Instant.now());
        if (!throttled) {
            change.ifPresent(c -> {
                recent.put(key, Instant.now());
                repo.create(c.userId(), c.passwordHash(), text);
                notifyAdmins(c.userId(), "PASSWORD_REQUEST", c.fullName() + " (" + c.email()
                        + ") asked to change their password. Confirm it's really them, then approve it in Users.");
                // If the real owner is still signed in somewhere, they learn about it.
                notifications.notify(c.userId(), "PASSWORD_ALERT", "Someone asked to change your password. "
                        + "If this wasn't you, message an admin so they reject it.", null);
            });
        }
        return new RequestResult(Delivery.ADMIN, "Request sent. If an account uses that email, an administrator "
                + "will review it. Once it's approved you can sign in with your new password. Requests expire after "
                + APPROVAL_WINDOW.toDays() + " days.");
    }

    public java.util.List<PasswordChangeRequest> pendingApprovals() {
        return requireRequests().pending(LocalDateTime.now().minus(APPROVAL_WINDOW));
    }

    public PasswordChangeRequest approve(int adminId, int requestId) {
        PasswordRequestRepository repo = requireRequests();
        PasswordChangeRequest request = repo.find(requestId)
                .orElseThrow(() -> new java.util.NoSuchElementException("Password request not found"));
        if (request.userId() == adminId) {
            throw new SecurityException("Another administrator has to approve a change to your own password");
        }
        PasswordChangeRequest approved = repo.approve(requestId, adminId, LocalDateTime.now().minus(APPROVAL_WINDOW));
        notifications.notify(approved.userId(), "PASSWORD_ALERT", "Your password was changed after an admin approved "
                + "your request. If this wasn't you, contact an admin immediately.", null);
        return approved;
    }

    public PasswordChangeRequest reject(int adminId, int requestId, String note) {
        String why = note == null || note.isBlank() ? null : note.trim();
        if (why != null && why.length() > 200) why = why.substring(0, 200);
        PasswordChangeRequest rejected = requireRequests().reject(requestId, adminId, why);
        notifications.notify(rejected.userId(), "PASSWORD_ALERT", "A request to change your password was rejected "
                + "by an admin. Your password is unchanged.", null);
        return rejected;
    }

    private PasswordRequestRepository requireRequests() {
        if (requests == null) throw new IllegalStateException("Password requests are not available");
        return requests;
    }

    /** An admin creates a link for a user; built from the admin's own request URL if none is configured. */
    public AdminLink issueForUser(int userId, String requestBaseUrl) {
        ResetLink link = auth.issueResetLink(userId);
        return new AdminLink(resetUrl(base(requestBaseUrl), link.token()), link.email(), link.fullName(),
                AuthService.resetLinkMinutes());
    }

    private void notifyAdmins(ResetLink link) {
        notifyAdmins(link.userId(), "PASSWORD_HELP", link.fullName() + " (" + link.email()
                + ") forgot their password. Open Users → Reset password to create a link and send it to them.");
    }

    /** Notifies every active admin except the account the message is about. */
    private void notifyAdmins(int aboutUserId, String type, String message) {
        for (User user : users.findAll()) {
            if (user instanceof Administrator && user.isActive() && user.getUserId() != aboutUserId) {
                notifications.notify(user.getUserId(), type, message, null);
            }
        }
    }

    private String base(String requestBaseUrl) {
        return publicUrl != null ? publicUrl : requestBaseUrl.replaceAll("/+$", "");
    }

    private static String resetUrl(String base, String token) {
        return base + "/reset-password.html?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
    }

    static boolean isLocal(String url) {
        return url != null && url.matches("^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?/?$");
    }
}
