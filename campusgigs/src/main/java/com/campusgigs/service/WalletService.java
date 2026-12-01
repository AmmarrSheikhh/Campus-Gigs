package com.campusgigs.service;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.dao.WalletRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.Client;
import com.campusgigs.model.TokenRequest;
import com.campusgigs.model.User;
import com.campusgigs.model.WalletView;
import java.math.BigDecimal;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Token wallets. Clients request tokens after paying off-platform; an administrator approves the
 * request once the payment is confirmed, which credits the wallet. Administrators can also add or
 * remove tokens manually. Every change is recorded in WALLET_ADJUSTMENTS with a reason.
 */
public class WalletService {
    public static final List<String> PAYMENT_METHODS =
            List.of("Bank transfer", "JazzCash", "Easypaisa", "Cash at campus office", "Other");
    static final BigDecimal MAX_PURCHASE = new BigDecimal("100000");
    static final BigDecimal MAX_ADJUSTMENT = new BigDecimal("1000000");
    private static final int MAX_PENDING = 3;
    private static final String DEFAULT_INSTRUCTIONS = "Pay a Campus Gigs administrator using one of "
            + "the methods below, then send this request with your payment reference (transaction ID or receipt "
            + "number). Tokens are added to your wallet as soon as an admin confirms the payment.";

    public record PurchaseInfo(String instructions, List<String> methods, BigDecimal maxAmount) {}

    private final UserRepository users;
    private final WalletRepository wallets;
    private final NotificationService notifications;
    private final String instructions;

    public WalletService(UserRepository users, WalletRepository wallets, NotificationService notifications,
                         String instructions) {
        this.users = Objects.requireNonNull(users);
        this.wallets = Objects.requireNonNull(wallets);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
        this.instructions = instructions == null || instructions.isBlank() ? DEFAULT_INSTRUCTIONS : instructions.trim();
    }

    /* ---------- Client: buy tokens ---------- */

    public PurchaseInfo purchaseInfo() {
        return new PurchaseInfo(instructions, PAYMENT_METHODS, MAX_PURCHASE);
    }

    public int requestTokens(int userId, BigDecimal amount, String method, String reference, String note) {
        User user = users.findById(userId);
        if (!(user instanceof Client) || !user.isActive()) throw new SecurityException("Active client account required");
        BigDecimal value = wholeTokens(amount, MAX_PURCHASE);
        if (method == null || !PAYMENT_METHODS.contains(method.trim())) {
            throw new IllegalArgumentException("Choose how you paid");
        }
        String ref = reference == null ? "" : reference.trim();
        if (ref.length() < 3) throw new IllegalArgumentException("Enter the payment reference (transaction ID or receipt number)");
        if (ref.length() > 80) throw new IllegalArgumentException("Keep the payment reference under 80 characters");
        String text = note == null || note.isBlank() ? null : note.trim();
        if (text != null && text.length() > 300) throw new IllegalArgumentException("Keep the note under 300 characters");
        if (wallets.countPending(userId) >= MAX_PENDING) {
            throw new IllegalStateException("You already have " + MAX_PENDING
                    + " requests waiting. Wait for an admin to review them first.");
        }
        int id = wallets.createRequest(userId, value, method.trim(), ref, text);
        notifyAdmins(user.getFullName() + " asked to buy " + value.toPlainString() + " tokens ("
                + method.trim() + " · " + ref + "). Check the payment, then approve it in Tokens.");
        return id;
    }

    public List<TokenRequest> myRequests(int userId) {
        return wallets.requestsForUser(userId);
    }

    /* ---------- Admin ---------- */

    public List<WalletView> wallets(String role, String query) {
        return wallets.wallets(role, query, 500);
    }

    public WalletView.Details details(int userId) {
        return wallets.details(userId).orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    public List<TokenRequest> requests(String status) {
        return wallets.requests(status, 300);
    }

    /** delta: positive adds tokens, negative removes them. */
    public BigDecimal adjust(int adminId, int userId, BigDecimal delta, String reason) {
        if (delta == null || delta.signum() == 0) throw new IllegalArgumentException("Enter how many tokens to add or remove");
        wholeTokens(delta.abs(), MAX_ADJUSTMENT);
        String why = requireReason(reason);
        BigDecimal balance = wallets.adjust(userId, adminId, delta, why);
        String change = (delta.signum() > 0 ? "added " : "removed ") + delta.abs().stripTrailingZeros().toPlainString();
        notifications.notify(userId, "WALLET_ADJUSTED", "An admin " + change + " tokens "
                + (delta.signum() > 0 ? "to" : "from") + " your wallet. New balance: "
                + balance.stripTrailingZeros().toPlainString() + ". Reason: " + why, null);
        return balance;
    }

    public TokenRequest approve(int adminId, int requestId, String note) {
        TokenRequest request = wallets.decide(requestId, adminId, true, blankToNull(note));
        notifications.notify(request.userId(), "TOKENS_APPROVED", "Your payment was confirmed: "
                + request.amount().stripTrailingZeros().toPlainString() + " tokens were added to your wallet.", null);
        return request;
    }

    public TokenRequest reject(int adminId, int requestId, String note) {
        String why = requireReason(note);
        TokenRequest request = wallets.decide(requestId, adminId, false, why);
        notifications.notify(request.userId(), "TOKENS_REJECTED", "Your request for "
                + request.amount().stripTrailingZeros().toPlainString() + " tokens wasn't approved. Reason: " + why, null);
        return request;
    }

    private void notifyAdmins(String message) {
        for (User user : users.findAll()) {
            if (user instanceof Administrator && user.isActive()) {
                notifications.notify(user.getUserId(), "TOKEN_REQUEST", message, null);
            }
        }
    }

    private static BigDecimal wholeTokens(BigDecimal amount, BigDecimal max) {
        if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("Enter a number of tokens above zero");
        if (amount.stripTrailingZeros().scale() > 0) throw new IllegalArgumentException("Use whole tokens");
        if (amount.compareTo(max) > 0) {
            throw new IllegalArgumentException("That's more than the limit of " + max.toPlainString() + " tokens");
        }
        return amount.setScale(0);
    }

    private static String requireReason(String reason) {
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty()) throw new IllegalArgumentException("Give a reason; it's saved and shown to the user");
        if (why.length() > 200) throw new IllegalArgumentException("Keep the reason under 200 characters");
        return why;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().substring(0, Math.min(200, value.trim().length()));
    }
}
