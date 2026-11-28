package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record GigSummary(int gigId, int clientId, Integer assignedFreelancerId,
                         String title, String description, BigDecimal budget,
                         LocalDateTime deadline, GigStatus status,
                         String submissionNotes, LocalDateTime createdAt,
                         List<SkillSummary> skills) {
    public GigSummary {
        skills = List.copyOf(skills);
    }
}
