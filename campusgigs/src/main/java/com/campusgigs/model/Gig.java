package com.campusgigs.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "GIGS")
public class Gig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "gig_id")
    private int gigId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @Column(name = "client_id", insertable = false, updatable = false)
    private int clientId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_freelancer_id")
    private User assignedFreelancer;

    @Column(name = "assigned_freelancer_id", insertable = false, updatable = false)
    private Integer assignedFreelancerId;

    @Column(length = 160, nullable = false)
    private String title;

    @Column(columnDefinition = "NVARCHAR(MAX)")
    private String description;

    @Column(name = "budget_tokens", precision = 12, scale = 2, nullable = false)
    private BigDecimal budgetTokens;

    @Column(nullable = false)
    private LocalDateTime deadline;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private GigStatus status = GigStatus.OPEN;

    @Column(name = "submission_notes", columnDefinition = "NVARCHAR(MAX)")
    private String submissionNotes;

    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "GIG_SKILLS",
            joinColumns = @JoinColumn(name = "gig_id"),
            inverseJoinColumns = @JoinColumn(name = "skill_id"))
    private Set<Skill> skills = new HashSet<>();

    @OneToMany(mappedBy = "gig", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<GigApplication> applications = new ArrayList<>();

    protected Gig() {}

    public int getGigId() { return gigId; }
    public int getClientId() { return clientId; }
    public Integer getAssignedFreelancerId() { return assignedFreelancerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public BigDecimal getBudgetTokens() { return budgetTokens; }
    public LocalDateTime getDeadline() { return deadline; }
    public GigStatus getStatus() { return status; }
    public String getSubmissionNotes() { return submissionNotes; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Set<Skill> getSkills() { return skills; }
    public List<GigApplication> getApplications() { return applications; }

    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setDeadline(LocalDateTime deadline) { this.deadline = deadline; }
    public void setStatus(GigStatus status) { this.status = status; }
    public void setSubmissionNotes(String submissionNotes) { this.submissionNotes = submissionNotes; }
    public void setAssignedFreelancer(User freelancer) { assignedFreelancer = freelancer; }
    public void setSkills(Set<Skill> skills) { this.skills = skills; }
}
