package com.campusgigs.model;

import java.time.LocalDateTime;

/** A freelancer's rating of the client they worked for on one completed gig. */
public record ClientReview(int reviewId, int gigId, String gigTitle, int clientId,
                           int freelancerId, int rating, String comment,
                           LocalDateTime createdAt) {}
