package com.campusgigs.dao;

import com.campusgigs.model.ClientRating;
import com.campusgigs.model.ClientReview;
import java.util.List;

public interface ClientReviewRepository {
    void create(int gigId, int clientId, int freelancerId, int rating, String comment);

    List<Integer> findReviewedGigIds(int freelancerId);

    List<ClientReview> findByClient(int clientId);

    /** Average rating per client that has at least one review. */
    List<ClientRating> ratings();
}
