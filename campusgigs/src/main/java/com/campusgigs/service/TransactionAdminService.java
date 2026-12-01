package com.campusgigs.service;

import com.campusgigs.dao.TransactionRepository;
import com.campusgigs.model.StatusChangeResult;
import com.campusgigs.model.TransactionDetails;
import com.campusgigs.model.TransactionView;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/** The admin Transactions screen: every escrow payment, its money trail, and manual status changes. */
public class TransactionAdminService {
    private static final int LIST_LIMIT = 300;

    private final TransactionRepository transactions;
    private final NotificationService notifications;

    public TransactionAdminService(TransactionRepository transactions, NotificationService notifications) {
        this.transactions = Objects.requireNonNull(transactions);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
    }

    public List<TransactionView> list(String status, String query) {
        return transactions.list(status, query, LIST_LIMIT);
    }

    public TransactionDetails details(int transactionId) {
        return transactions.details(transactionId)
                .orElseThrow(() -> new NoSuchElementException("Transaction not found"));
    }

    public StatusChangeResult changeStatus(int transactionId, int adminId, String status, String reason) {
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty()) throw new IllegalArgumentException("Give a reason; it is saved and shown to both people");
        if (why.length() > 200) throw new IllegalArgumentException("Keep the reason under 200 characters");
        if (status == null || status.isBlank()) throw new IllegalArgumentException("Choose the new status");
        StatusChangeResult result = transactions.changeStatus(transactionId, adminId, status, why);
        String amount = result.amount().stripTrailingZeros().toPlainString();
        String gig = "“" + result.gigTitle() + "”";
        String toClient;
        String toFreelancer;
        switch (result.toStatus()) {
            case "RELEASED" -> {
                toClient = "An admin released the " + amount + " token payment for " + gig + " to the freelancer.";
                toFreelancer = "An admin released " + amount + " tokens to you for " + gig + ".";
            }
            case "REFUNDED" -> {
                toClient = "An admin refunded " + amount + " tokens to you for " + gig + ". The gig was cancelled.";
                toFreelancer = "An admin refunded the payment for " + gig + " to the client. The gig was cancelled.";
            }
            case "FROZEN" -> {
                toClient = "An admin froze the payment for " + gig + " and opened a review.";
                toFreelancer = toClient;
            }
            default -> {
                toClient = "An admin unfroze the payment for " + gig + ". Work can continue.";
                toFreelancer = toClient;
            }
        }
        notifications.notify(result.clientId(), "PAYMENT_UPDATED", toClient + " Reason: " + why, result.gigId());
        if (result.freelancerId() != null) {
            notifications.notify(result.freelancerId(), "PAYMENT_UPDATED", toFreelancer + " Reason: " + why,
                    result.gigId());
        }
        return result;
    }
}
