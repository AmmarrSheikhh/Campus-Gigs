package com.campusgigs.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** A project a freelancer shows in their portfolio (done outside or before Campus Gigs). */
public record PortfolioProject(int projectId, int freelancerId, String title, String description,
                               String projectUrl, List<String> tech, LocalDate completedOn,
                               LocalDateTime createdAt) {
    public PortfolioProject {
        tech = tech == null ? List.of() : List.copyOf(tech);
    }
}
