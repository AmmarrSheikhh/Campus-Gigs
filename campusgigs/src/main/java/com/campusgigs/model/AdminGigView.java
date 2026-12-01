package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A gig as listed on the admin Gigs screen. */
public record AdminGigView(int gigId, String title, String description, BigDecimal budget,
                           LocalDateTime deadline, String status, LocalDateTime createdAt,
                           int clientId, String clientName, Integer freelancerId,
                           String freelancerName, int applicationCount) {}
