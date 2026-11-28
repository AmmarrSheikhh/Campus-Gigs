package com.campusgigs.service;

import com.campusgigs.dao.GigActivityRepository;
import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.GigActivity;
import com.campusgigs.model.LedgerEntry;
import java.util.List;

public final class AdminActivityService {
    public record ActivityHistory(List<GigActivity> gigs, List<LedgerEntry> transactions) {}

    private final UserRepository users;
    private final GigActivityRepository gigs;
    private final LedgerReadRepository ledger;

    public AdminActivityService(UserRepository users, GigActivityRepository gigs,
                                LedgerReadRepository ledger) {
        this.users = users;
        this.gigs = gigs;
        this.ledger = ledger;
    }

    public ActivityHistory forUser(int userId) {
        if (users.findById(userId) == null) {
            throw new IllegalArgumentException("User not found");
        }
        return new ActivityHistory(gigs.findByUser(userId), ledger.findByUser(userId));
    }
}
