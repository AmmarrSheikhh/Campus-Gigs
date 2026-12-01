package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Everything an administrator needs to decide (or review) a dispute: both parties, the gig
 * contract, how far the work got, and, once resolved, the outcome.
 */
public record AdminDisputeView(int disputeId, int gigId, String gigTitle, String gigDescription,
                               BigDecimal amount, LocalDateTime deadline,
                               LocalDateTime gigCreatedAt, String gigStatus,
                               boolean workSubmitted, String submissionNotes,
                               int tasksDone, int tasksTotal,
                               int clientId, String clientName, String clientEmail,
                               Integer freelancerId, String freelancerName, String freelancerEmail,
                               int raisedBy, String raisedByName, String raisedByRole,
                               String reason, String status, LocalDateTime createdAt,
                               LocalDateTime resolvedAt, String resolutionType,
                               BigDecimal freelancerAmount, BigDecimal clientAmount,
                               String resolutionNotes, String resolvedByName,
                               List<String> allowedResolutions) {

    /**
     * The person who raised the dispute is asking for their own side: a client raising it
     * cannot be answered with a full release to the freelancer, and a freelancer raising it
     * cannot be answered with a full refund to the client. A split is always possible.
     */
    public static List<String> allowedFor(String raisedByRole) {
        if ("CLIENT".equals(raisedByRole)) return List.of("REFUND", "SPLIT");
        if ("FREELANCER".equals(raisedByRole)) return List.of("RELEASE", "SPLIT");
        return List.of("RELEASE", "REFUND", "SPLIT");
    }
}
