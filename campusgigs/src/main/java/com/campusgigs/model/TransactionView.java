package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * An escrow transaction (the payment held for one gig) as the admin Transactions screen shows it.
 * allowedStatuses lists what an administrator may change the status to right now.
 */
public record TransactionView(int transactionId, int gigId, String gigTitle, String gigStatus,
                              int clientId, String clientName, Integer freelancerId,
                              String freelancerName, BigDecimal amount, String status,
                              LocalDateTime createdAt, LocalDateTime updatedAt,
                              Integer openDisputeId, List<String> allowedStatuses) {

    /**
     * Admin status changes that keep balances consistent:
     * HELD can be released (needs a hired freelancer), refunded, or frozen (opens an admin dispute);
     * FROZEN can be unfrozen back to HELD (a release/refund/split goes through the dispute);
     * RELEASED, REFUNDED and SPLIT are settled: the tokens are already in someone's wallet.
     */
    public static List<String> allowedFrom(String status, String gigStatus, Integer freelancerId) {
        boolean working = freelancerId != null
                && ("IN_PROGRESS".equals(gigStatus) || "SUBMITTED".equals(gigStatus));
        if ("HELD".equals(status)) {
            if (working) return List.of("RELEASED", "REFUNDED", "FROZEN");
            if ("OPEN".equals(gigStatus)) return List.of("REFUNDED");
            return List.of();
        }
        if ("FROZEN".equals(status) && "DISPUTED".equals(gigStatus)) return List.of("HELD");
        return List.of();
    }
}
