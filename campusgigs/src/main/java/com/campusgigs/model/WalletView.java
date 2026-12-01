package com.campusgigs.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * One user's tokens as the admin Tokens screen shows them: spendable balance, tokens currently
 * locked in escrow for their gigs, tokens bought through approved purchase requests.
 */
public record WalletView(int userId, String fullName, String email, String role, String status,
                         BigDecimal balance, BigDecimal inEscrow, BigDecimal purchased,
                         int pendingRequests) {

    /** A wallet with its full history, for the admin's details panel. */
    public record Details(WalletView wallet, List<WalletAdjustment> adjustments, List<TokenRequest> requests) {}
}
