package com.campusgigs.model;

import java.time.LocalDateTime;

/** A client's rating (1-5) and comment for a freelancer on a completed gig. */
public record Review(int reviewId, int gigId, String gigTitle, int clientId, String clientName,
                     int freelancerId, int rating, String comment, LocalDateTime createdAt) {}
