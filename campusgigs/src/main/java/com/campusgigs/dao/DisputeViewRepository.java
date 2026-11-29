package com.campusgigs.dao;

import com.campusgigs.model.DisputeView;
import java.util.List;
import java.util.Optional;

public interface DisputeViewRepository {
    /** Disputes on gigs where the user is the client or the hired freelancer. */
    List<DisputeView> findForUser(int userId);

    Optional<DisputeView> findById(int disputeId);
}
