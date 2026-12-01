package com.campusgigs.model;

import java.math.BigDecimal;

/** Result of an admin removing a gig: who to notify and how much was refunded. */
public record RemovedGig(int gigId, String title, int clientId, Integer freelancerId,
                         BigDecimal refunded) {}
