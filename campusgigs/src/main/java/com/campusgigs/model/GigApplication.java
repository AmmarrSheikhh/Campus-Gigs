package com.campusgigs.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "GIG_APPLICATIONS",
        uniqueConstraints = @UniqueConstraint(name = "uq_gig_application_pair",
                columnNames = {"gig_id", "freelancer_id"}))
public class GigApplication {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "application_id")
    private int applicationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gig_id", nullable = false)
    private Gig gig;

    @Column(name = "gig_id", insertable = false, updatable = false)
    private int gigId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "freelancer_id", nullable = false)
    private Freelancer freelancer;

    @Column(name = "freelancer_id", insertable = false, updatable = false)
    private int freelancerId;

    @Column(name = "cover_note", columnDefinition = "NVARCHAR(MAX)", nullable = false)
    private String coverNote;

    @Column(name = "bid_tokens", precision = 12, scale = 2)
    private BigDecimal proposedBid;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private ApplicationStatus status = ApplicationStatus.PENDING;

    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected GigApplication() {}

    public GigApplication(Gig gig, Freelancer freelancer, String coverNote,
                          BigDecimal proposedBid) {
        this.gig = gig;
        this.freelancer = freelancer;
        this.coverNote = coverNote;
        this.proposedBid = proposedBid;
    }

    public int getApplicationId() { return applicationId; }
    public int getGigId() { return gigId; }
    public int getFreelancerId() { return freelancerId; }
    public String getCoverNote() { return coverNote; }
    public BigDecimal getProposedBid() { return proposedBid; }
    public ApplicationStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Gig getGig() { return gig; }
    public Freelancer getFreelancer() { return freelancer; }
    public void setStatus(ApplicationStatus status) { this.status = status; }
}
