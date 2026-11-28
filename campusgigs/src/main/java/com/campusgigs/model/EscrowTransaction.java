package com.campusgigs.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ESCROW_TRANSACTIONS")
public class EscrowTransaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transaction_id")
    private int id;
    @Column(name = "gig_id", nullable = false, unique = true)
    private int gigId;
    @Column(name = "client_id", nullable = false)
    private Integer clientId;
    @Column(name = "freelancer_id")
    private Integer freelancerId;
    @Column(name = "amount_tokens", precision = 12, scale = 2, nullable = false)
    private BigDecimal amount;
    @Column(length = 20, nullable = false)
    private String status;
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();

    protected EscrowTransaction() {}
    public EscrowTransaction(int gigId, BigDecimal amount) {
        this.gigId = gigId;
        this.amount = amount;
        this.status = "HELD";
    }
    public int getId() { return id; }
    public int getGigId() { return gigId; }
    public BigDecimal getAmount() { return amount; }
    public String getStatus() { return status; }
}
