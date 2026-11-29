package com.campusgigs.dao;

import com.campusgigs.model.Review;
import java.util.List;

public interface ReviewRepository {
    /**
     * Stores the review and refreshes the freelancer's average rating in one transaction.
     *
     * @throws IllegalStateException when the gig already has a review
     */
    void create(int gigId, int clientId, int freelancerId, int rating, String comment);

    List<Review> findByFreelancer(int freelancerId);

    List<Integer> findReviewedGigIds(int clientId);
}
