package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A dispute as shown to the client / freelancer involved in it. */
public record DisputeView(int disputeId, int gigId, String gigTitle, int clientId,
                          Integer freelancerId, int raisedBy, String raisedByName, String reason,
                          String status, String resolutionNotes, LocalDateTime createdAt,
                          LocalDateTime resolvedAt, String resolutionType,
                          BigDecimal freelancerAmount, BigDecimal clientAmount) {}
