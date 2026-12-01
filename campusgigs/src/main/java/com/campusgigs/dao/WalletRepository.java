package com.campusgigs.dao;

import com.campusgigs.model.TokenRequest;
import com.campusgigs.model.WalletView;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Wallet balances, admin adjustments and token purchase requests. */
public interface WalletRepository {
    List<WalletView> wallets(String role, String query, int limit);

    Optional<WalletView.Details> details(int userId);

    /** Adds (positive) or removes (negative) tokens atomically; returns the new balance. */
    BigDecimal adjust(int userId, int adminId, BigDecimal delta, String reason);

    int createRequest(int userId, BigDecimal amount, String method, String reference, String note);

    int countPending(int userId);

    List<TokenRequest> requestsForUser(int userId);

    /** status: PENDING, APPROVED, REJECTED or ALL. */
    List<TokenRequest> requests(String status, int limit);

    /** Approves (crediting the tokens) or rejects a pending request atomically. */
    TokenRequest decide(int requestId, int adminId, boolean approve, String adminNote);
}
