package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ApplicationSummary(int applicationId, int gigId, int freelancerId,
                                 String freelancerName, String coverNote,
                                 BigDecimal proposedBid, ApplicationStatus status,
                                 LocalDateTime createdAt) {}
