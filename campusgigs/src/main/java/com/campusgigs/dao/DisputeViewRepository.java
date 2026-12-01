package com.campusgigs.dao;

import com.campusgigs.model.AdminDisputeView;
import com.campusgigs.model.DisputeView;
import java.util.List;
import java.util.Optional;

public interface DisputeViewRepository {
    /** Disputes on gigs where the user is the client or the hired freelancer. */
    List<DisputeView> findForUser(int userId);

    Optional<DisputeView> findById(int disputeId);

    /** Admin view of every dispute with the given status (OPEN or RESOLVED). */
    List<AdminDisputeView> findForAdmin(String status);

    Optional<AdminDisputeView> findAdminById(int disputeId);
}
