package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Everything a client sees when opening a freelancer's profile. */
public record FreelancerShowcase(int userId, String fullName, String bio, BigDecimal hourlyRate,
                                 BigDecimal rating, int reviewCount, List<SkillSummary> skills,
                                 LocalDateTime memberSince, List<PortfolioProject> projects,
                                 List<CompletedGig> completedGigs, List<Review> reviews) {}
