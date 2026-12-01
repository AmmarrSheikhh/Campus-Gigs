package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** One escrow transaction with every token movement and every admin status change on it. */
public record TransactionDetails(TransactionView transaction, String gigDescription,
                                 LocalDateTime deadline, List<Movement> movements,
                                 List<StatusChange> changes) {

    /** A ledger entry for this gig (LOCK, RELEASE, REFUND or OVERRIDE). */
    public record Movement(int entryId, int userId, String userName, String type,
                           BigDecimal amount, LocalDateTime createdAt) {}

    /** An administrator's manual status change. */
    public record StatusChange(String fromStatus, String toStatus, String adminName,
                               String reason, LocalDateTime createdAt) {}
}
