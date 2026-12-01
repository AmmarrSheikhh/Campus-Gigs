package com.campusgigs.dao;

import com.campusgigs.model.AdminGigView;
import com.campusgigs.model.RemovedGig;
import java.util.List;

/** Platform-wide administration that changes several tables at once. */
public interface AdminRepository {
    enum Deletion { DELETED, ANONYMISED }

    /** scope: ACTIVE (open, in progress, submitted, disputed), ALL, or a single gig status. */
    List<AdminGigView> listGigs(String scope, String query, int limit);

    /** Cancels an open / in-progress / submitted gig and refunds its held escrow to the client. */
    RemovedGig removeGig(int gigId);

    /**
     * Removes an account. Accounts with no gigs, payments or disputes are deleted outright;
     * accounts with history are anonymised and marked DELETED so the ledger stays intact.
     */
    Deletion deleteUser(int userId);
}
