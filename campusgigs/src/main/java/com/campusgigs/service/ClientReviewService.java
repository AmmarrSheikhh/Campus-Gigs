package com.campusgigs.service;

import com.campusgigs.dao.ClientReviewRepository;
import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Client;
import com.campusgigs.model.ClientRating;
import com.campusgigs.model.ClientReview;
import com.campusgigs.model.Freelancer;
import com.campusgigs.model.GigStatus;
import com.campusgigs.model.GigSummary;
import com.campusgigs.model.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/** Freelancers rate the clients they worked for, so other freelancers can see who is good to work with. */
public class ClientReviewService {
    /** A client's public reputation. Reviewer identities are not exposed. */
    public record ClientProfile(int clientId, String fullName, LocalDateTime memberSince,
                                BigDecimal rating, int reviewCount, List<ClientReview> reviews) {}

    private final UserRepository users;
    private final GigRepository gigs;
    private final ClientReviewRepository reviews;
    private final NotificationService notifications;

    public ClientReviewService(UserRepository users, GigRepository gigs,
                               ClientReviewRepository reviews, NotificationService notifications) {
        this.users = Objects.requireNonNull(users);
        this.gigs = Objects.requireNonNull(gigs);
        this.reviews = Objects.requireNonNull(reviews);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
    }

    public void review(int freelancerId, int gigId, Integer rating, String comment) {
        User freelancer = users.findById(freelancerId);
        if (!(freelancer instanceof Freelancer) || !freelancer.isActive()) {
            throw new SecurityException("Active freelancer account required");
        }
        GigSummary gig = gigs.findById(gigId).orElseThrow(() -> new NoSuchElementException("Gig not found"));
        if (gig.assignedFreelancerId() == null || gig.assignedFreelancerId() != freelancerId) {
            throw new SecurityException("Only the freelancer who did this gig can rate its client");
        }
        if (gig.status() != GigStatus.COMPLETED) {
            throw new IllegalStateException("You can rate the client once the gig is completed");
        }
        if (rating == null || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        String text = comment == null || comment.isBlank() ? null : comment.trim();
        if (text != null && text.length() > 1000) {
            throw new IllegalArgumentException("Review cannot exceed 1000 characters");
        }
        reviews.create(gigId, gig.clientId(), freelancerId, rating, text);
        notifications.notify(gig.clientId(), "NEW_CLIENT_REVIEW", "A freelancer gave you "
                + rating + " star" + (rating == 1 ? "" : "s") + " for “" + gig.title() + "”", gigId);
    }

    public List<Integer> reviewedGigIds(int freelancerId) {
        return reviews.findReviewedGigIds(freelancerId);
    }

    public ClientProfile profile(int clientId) {
        User user = users.findById(clientId);
        if (!(user instanceof Client)) throw new NoSuchElementException("Client not found");
        List<ClientReview> received = reviews.findByClient(clientId).stream()
                .map(r -> new ClientReview(r.reviewId(), r.gigId(), r.gigTitle(), r.clientId(), 0,
                        r.rating(), r.comment(), r.createdAt()))
                .toList();
        BigDecimal average = received.isEmpty() ? null
                : BigDecimal.valueOf(received.stream().mapToInt(ClientReview::rating).average().orElse(0))
                        .setScale(1, RoundingMode.HALF_UP);
        return new ClientProfile(clientId, user.getFullName(), user.getCreatedAt(), average,
                received.size(), received);
    }

    public List<ClientRating> ratings() {
        return reviews.ratings();
    }
}
