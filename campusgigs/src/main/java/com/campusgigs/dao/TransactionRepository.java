package com.campusgigs.dao;

import com.campusgigs.model.StatusChangeResult;
import com.campusgigs.model.TransactionDetails;
import com.campusgigs.model.TransactionView;
import java.util.List;
import java.util.Optional;

/** Admin view and control of escrow transactions. */
public interface TransactionRepository {
    /** status: ALL or one escrow status; query matches gig title, client or freelancer name. */
    List<TransactionView> list(String status, String query, int limit);

    Optional<TransactionDetails> details(int transactionId);

    /** Moves the money, updates gig and escrow, writes the ledger and the audit row atomically. */
    StatusChangeResult changeStatus(int transactionId, int adminId, String toStatus, String reason);
}
