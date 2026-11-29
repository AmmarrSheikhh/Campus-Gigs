package com.campusgigs.service;

import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.PortfolioRepository;
import com.campusgigs.dao.ReviewRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;

/** Freelancer portfolio projects, client reviews and the public freelancer profile. */
public class PortfolioService {
    public record ProjectInput(String title, String description, String projectUrl,
                               List<String> tech, LocalDate completedOn) {}

    private static final int MAX_TECH_TAGS = 10;

    private final UserRepository users;
    private final GigRepository gigs;
    private final PortfolioRepository projects;
    private final ReviewRepository reviews;
    private final NotificationService notifications;

    public PortfolioService(UserRepository users, GigRepository gigs,
                            PortfolioRepository projects, ReviewRepository reviews) {
        this(users, gigs, projects, reviews, NotificationService.disabled());
    }

    public PortfolioService(UserRepository users, GigRepository gigs,
                            PortfolioRepository projects, ReviewRepository reviews,
                            NotificationService notifications) {
        this.users = Objects.requireNonNull(users);
        this.gigs = Objects.requireNonNull(gigs);
        this.projects = Objects.requireNonNull(projects);
        this.reviews = Objects.requireNonNull(reviews);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
    }

    /* ---------- Portfolio projects ---------- */

    public List<PortfolioProject> listProjects(int freelancerId) {
        requireFreelancer(freelancerId);
        return projects.findByFreelancer(freelancerId);
    }

    public int addProject(int freelancerId, ProjectInput input) {
        requireFreelancer(freelancerId);
        ProjectInput clean = validate(input);
        return projects.create(freelancerId, clean.title(), clean.description(),
                clean.projectUrl(), clean.tech(), clean.completedOn());
    }

    public void updateProject(int freelancerId, int projectId, ProjectInput input) {
        requireFreelancer(freelancerId);
        ProjectInput clean = validate(input);
        if (!projects.update(projectId, freelancerId, clean.title(), clean.description(),
                clean.projectUrl(), clean.tech(), clean.completedOn())) {
            throw new NoSuchElementException("Project not found");
        }
    }

    public void deleteProject(int freelancerId, int projectId) {
        requireFreelancer(freelancerId);
        if (!projects.delete(projectId, freelancerId)) {
            throw new NoSuchElementException("Project not found");
        }
    }

    /* ---------- Public profile ---------- */

    public FreelancerShowcase showcase(int freelancerId) {
        Freelancer freelancer = requireFreelancer(freelancerId);
        if (!freelancer.isActive()) throw new NoSuchElementException("Freelancer not found");
        // Client identity is never exposed on a public profile.
        List<Review> received = reviews.findByFreelancer(freelancerId).stream()
                .map(r -> new Review(r.reviewId(), r.gigId(), r.gigTitle(), 0, null,
                        r.freelancerId(), r.rating(), r.comment(), r.createdAt()))
                .toList();
        BigDecimal average = received.isEmpty() ? null
                : BigDecimal.valueOf(received.stream().mapToInt(Review::rating).average().orElse(0))
                        .setScale(1, RoundingMode.HALF_UP);
        List<SkillSummary> skills = freelancer.getSkills().stream()
                .sorted((l, r) -> String.CASE_INSENSITIVE_ORDER.compare(l.getSkillName(), r.getSkillName()))
                .map(s -> new SkillSummary(s.getSkillId(), s.getSkillName()))
                .toList();
        return new FreelancerShowcase(freelancer.getUserId(), freelancer.getFullName(),
                freelancer.getBio(), freelancer.getHourlyRate(), average, received.size(), skills,
                freelancer.getCreatedAt(), projects.findByFreelancer(freelancerId),
                projects.findCompletedGigs(freelancerId), received);
    }

    /* ---------- Reviews ---------- */

    public void review(int clientId, int gigId, Integer rating, String comment) {
        User client = users.findById(clientId);
        if (!(client instanceof Client) || !client.isActive()) {
            throw new SecurityException("Active client account required");
        }
        GigSummary gig = gigs.findById(gigId)
                .orElseThrow(() -> new NoSuchElementException("Gig not found"));
        if (gig.clientId() != clientId) {
            throw new SecurityException("Only the gig owner can review this gig");
        }
        if (gig.status() != GigStatus.COMPLETED || gig.assignedFreelancerId() == null) {
            throw new IllegalStateException("You can leave a review after approving the work");
        }
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        String text = comment == null || comment.isBlank() ? null : comment.trim();
        if (text != null && text.length() > 1000) {
            throw new IllegalArgumentException("Review cannot exceed 1000 characters");
        }
        reviews.create(gigId, clientId, gig.assignedFreelancerId(), rating, text);
        notifications.notify(gig.assignedFreelancerId(), "NEW_REVIEW", "You received a "
                + rating + "-star review for “" + gig.title() + "”", gigId);
    }

    public List<Integer> reviewedGigIds(int clientId) {
        return reviews.findReviewedGigIds(clientId);
    }

    /* ---------- Helpers ---------- */

    private Freelancer requireFreelancer(int userId) {
        User user = users.findById(userId);
        if (!(user instanceof Freelancer freelancer)) {
            throw new NoSuchElementException("Freelancer not found");
        }
        return freelancer;
    }

    private static ProjectInput validate(ProjectInput input) {
        if (input == null) throw new IllegalArgumentException("Project details are required");
        String title = input.title() == null ? "" : input.title().trim();
        if (title.isEmpty()) throw new IllegalArgumentException("Project title is required");
        if (title.length() > 120) throw new IllegalArgumentException("Project title cannot exceed 120 characters");

        String description = input.description() == null || input.description().isBlank()
                ? null : input.description().trim();
        if (description != null && description.length() > 2000) {
            throw new IllegalArgumentException("Description cannot exceed 2000 characters");
        }

        String url = input.projectUrl() == null || input.projectUrl().isBlank()
                ? null : input.projectUrl().trim();
        if (url != null) {
            if (url.length() > 300) throw new IllegalArgumentException("Link cannot exceed 300 characters");
            String lower = url.toLowerCase(Locale.ROOT);
            if (!(lower.startsWith("https://") || lower.startsWith("http://")) || url.matches(".*\\s.*")) {
                throw new IllegalArgumentException("Link must start with http:// or https://");
            }
        }

        LinkedHashSet<String> tags = new LinkedHashSet<>();
        if (input.tech() != null) {
            for (String tag : input.tech()) {
                if (tag == null || tag.isBlank()) continue;
                String clean = tag.trim().replace(",", " ");
                if (clean.length() > 30) throw new IllegalArgumentException("Each tech tag can be at most 30 characters");
                tags.add(clean);
            }
        }
        if (tags.size() > MAX_TECH_TAGS) {
            throw new IllegalArgumentException("Use at most " + MAX_TECH_TAGS + " tech tags");
        }

        if (input.completedOn() != null && input.completedOn().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("Completion date cannot be in the future");
        }
        return new ProjectInput(title, description, url, new ArrayList<>(tags), input.completedOn());
    }
}
