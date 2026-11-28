package com.campusgigs.model;

import jakarta.persistence.*;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "LEDGER_ENTRIES")
public class LedgerEntry implements Serializable {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "entry_id")
    private int id;
    @Column(name = "user_id")
    private Integer userId;
    @Column(name = "gig_id")
    private Integer gigId;
    @Column(name = "type", length = 20, nullable = false)
    private String entryType;
    @Column(precision = 12, scale = 2, nullable = false)
    private BigDecimal amount;
    @Column(name = "balance_after", precision = 12, scale = 2)
    private BigDecimal balanceAfter;
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected LedgerEntry() {}
    public LedgerEntry(Integer userId, Integer gigId, String entryType,
                       BigDecimal amount, BigDecimal balanceAfter) {
        this.userId = userId;
        this.gigId = gigId;
        this.entryType = entryType;
        this.amount = amount;
        this.balanceAfter = balanceAfter;
    }
    public int getId() { return id; }
    public Integer getUserId() { return userId; }
    public Integer getGigId() { return gigId; }
    public String getEntryType() { return entryType; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
