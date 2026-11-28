package com.campusgigs.model;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

public class ActivitySnapshot implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String snapshotId;
    private final LocalDateTime createdAt;
    private final List<DisputeRecord> disputes;
    private final List<TransactionRecord> transactions;

    public ActivitySnapshot(List<DisputeRecord> disputes,
                            List<TransactionRecord> transactions) {
        this.snapshotId = "snapshot-" + System.currentTimeMillis();
        this.createdAt = LocalDateTime.now();
        this.disputes = List.copyOf(disputes);
        this.transactions = List.copyOf(transactions);
    }
    public String getSnapshotId() { return snapshotId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<DisputeRecord> getDisputes() { return disputes; }
    public List<TransactionRecord> getTransactions() { return transactions; }
}
