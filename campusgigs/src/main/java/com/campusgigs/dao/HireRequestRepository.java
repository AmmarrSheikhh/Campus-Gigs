package com.campusgigs.dao;

import com.campusgigs.model.HireRequest;
import java.util.List;
import java.util.Optional;

public interface HireRequestRepository {
    /** @throws IllegalStateException when a pending request already exists for this gig and freelancer */
    int create(int gigId, int clientId, int freelancerId);

    Optional<HireRequest> findById(int requestId);

    /** Pending requests whose gig is still open. */
    List<HireRequest> findPendingForFreelancer(int freelancerId);

    /** Moves a PENDING request to the given status. @return false if it was no longer pending */
    boolean resolve(int requestId, String status);

    /** Closes every other pending request for the gig (it has been filled). */
    void closeOthers(int gigId, int keepRequestId);
}
