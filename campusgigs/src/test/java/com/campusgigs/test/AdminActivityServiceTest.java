package com.campusgigs.test;

import com.campusgigs.dao.GigActivityRepository;
import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Client;
import com.campusgigs.model.GigActivity;
import com.campusgigs.model.LedgerEntry;
import com.campusgigs.model.User;
import com.campusgigs.service.AdminActivityService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AdminActivityServiceTest {
    @Test
    void returnsGigAndLedgerActivityForExistingUser() {
        User user = new Client("Client", "client@example.com", "hash", "CS", "A");
        UserRepository users = users(Map.of(7, user));
        GigActivity gig = new GigActivity(12, "Poster design", "COMPLETED",
                LocalDateTime.of(2025, 1, 2, 10, 0));
        LedgerEntry entry = new LedgerEntry(7, 12, "LOCK",
                new BigDecimal("25.00"), new BigDecimal("975.00"));
        AdminActivityService service = new AdminActivityService(users,
                userId -> List.of(gig), ledgerFor(userId -> List.of(entry)));

        AdminActivityService.ActivityHistory history = service.forUser(7);

        assertEquals(List.of(gig), history.gigs());
        assertEquals(List.of(entry), history.transactions());
    }

    @Test
    void rejectsUnknownUserBeforeLoadingActivity() {
        UserRepository users = users(Map.of());
        AdminActivityService service = new AdminActivityService(users,
                userId -> fail("Gig activity should not be queried"),
                ledgerFor(userId -> fail("Ledger activity should not be queried")));

        assertThrows(IllegalArgumentException.class, () -> service.forUser(99));
    }

    private static UserRepository users(Map<Integer, User> users) {
        return new UserRepository() {
            @Override public void save(User user) {}
            @Override public User findByEmail(String email) { return null; }
            @Override public User findById(int id) { return users.get(id); }
            @Override public List<User> findAll() { return List.copyOf(users.values()); }
            @Override public void updateProfile(User user) {}
            @Override public void updateStatus(int id, String status) {}
        };
    }

    private static LedgerReadRepository ledgerFor(
            java.util.function.IntFunction<List<LedgerEntry>> entries) {
        return new LedgerReadRepository() {
            @Override public List<LedgerEntry> findByUser(int userId) { return entries.apply(userId); }
            @Override public List<LedgerEntry> findAllChronological() { return List.of(); }
        };
    }
}
