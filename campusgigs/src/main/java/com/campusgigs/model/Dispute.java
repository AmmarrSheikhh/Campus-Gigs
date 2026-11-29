package com.campusgigs.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "DISPUTES")
public class Dispute {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "dispute_id")
    private int id;
    @Column(name = "gig_id", nullable = false)
    private int gigId;
    @Column(name = "raised_by_user_id", nullable = false)
    private int raisedBy;
    @Column(columnDefinition = "NVARCHAR(MAX)", nullable = false)
    private String reason;
    @Column(length = 20, nullable = false)
    private String status = "OPEN";
    @Column(name = "resolution_notes", columnDefinition = "NVARCHAR(MAX)")
    private String resolutionNotes;
    @Column(name = "resolved_by_admin_id")
    private Integer resolvedBy;
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    protected Dispute() {}
    public Dispute(int gigId, int raisedBy, String reason) {
        this.gigId = gigId;
        this.raisedBy = raisedBy;
        this.reason = reason;
    }
    public int getId() { return id; }
    public int getGigId() { return gigId; }
    public int getRaisedBy() { return raisedBy; }
    public String getReason() { return reason; }
    public String getStatus() { return status; }
}
