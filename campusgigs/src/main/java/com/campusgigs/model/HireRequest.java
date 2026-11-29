package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A client's request to hire a specific freelancer for one of their open gigs. */
public record HireRequest(int requestId, int gigId, String gigTitle, String gigDescription,
                          BigDecimal budget, LocalDateTime deadline, int clientId,
                          String clientName, int freelancerId, String status,
                          LocalDateTime createdAt) {}
