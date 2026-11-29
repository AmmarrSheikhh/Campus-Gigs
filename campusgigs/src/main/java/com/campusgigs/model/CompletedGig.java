package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A gig a freelancer finished on Campus Gigs, shown on their public profile. */
public record CompletedGig(int gigId, String title, BigDecimal budget, LocalDateTime postedAt) {}
