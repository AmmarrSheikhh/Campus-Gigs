package com.campusgigs.service;

import com.campusgigs.dao.AdminRepository;
import com.campusgigs.dao.AdminRepository.Deletion;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.AdminGigView;
import com.campusgigs.model.RemovedGig;
import com.campusgigs.model.User;
import java.util.List;
import java.util.NoSuchElementException;

public class AdminService {
    private static final int GIG_LIST_LIMIT = 300;

    private final UserRepository users;
    private final AdminRepository admin;
    private final NotificationService notifications;

    public AdminService(UserRepository users) {
        this(users, null, NotificationService.disabled());
    }

    public AdminService(UserRepository users, AdminRepository admin, NotificationService notifications) {
        this.users = users;
        this.admin = admin;
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
    }

    /** Every account except deleted ones. */
    public List<User> listUsers() {
        return users.findAll().stream()
                .filter(user -> !"DELETED".equals(user.getAccountStatus()))
                .toList();
    }

    public void updateStatus(int id, String status) {
        if (!"ACTIVE".equals(status) && !"SUSPENDED".equals(status)) {
            throw new IllegalArgumentException("Status must be ACTIVE or SUSPENDED");
        }
        User user = users.findById(id);
        if (user == null) {
            throw new IllegalArgumentException("User not found");
        }
        if ("DELETED".equals(user.getAccountStatus())) {
            throw new IllegalStateException("This account was deleted");
        }
        users.updateStatus(id, status);
    }

    /** Returns DELETED (removed outright) or ANONYMISED (kept as "Deleted user" for payment history). */
    public Deletion deleteUser(int adminId, int userId) {
        if (adminId == userId) throw new IllegalArgumentException("You can't delete your own account");
        if (users.findById(userId) == null) throw new NoSuchElementException("User not found");
        return requireAdmin().deleteUser(userId);
    }

    public List<AdminGigView> listGigs(String scope, String query) {
        return requireAdmin().listGigs(scope, query, GIG_LIST_LIMIT);
    }

    /** Cancels a gig on the admin's authority, refunds the escrow and tells both parties why. */
    public RemovedGig removeGig(int gigId, String reason) {
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty()) throw new IllegalArgumentException("Give a reason so the client knows why");
        if (why.length() > 160) throw new IllegalArgumentException("Keep the reason under 160 characters");
        RemovedGig removed = requireAdmin().removeGig(gigId);
        String refund = removed.refunded().signum() > 0
                ? " " + removed.refunded().toPlainString() + " tokens were refunded to your wallet." : "";
        notifications.notify(removed.clientId(), "GIG_REMOVED", "An admin removed your gig “"
                + removed.title() + "”." + refund + " Reason: " + why, gigId);
        if (removed.freelancerId() != null) {
            notifications.notify(removed.freelancerId(), "GIG_REMOVED", "An admin removed “"
                    + removed.title() + "”, the gig you were working on. Reason: " + why, gigId);
        }
        return removed;
    }

    private AdminRepository requireAdmin() {
        if (admin == null) throw new IllegalStateException("Administration is not available");
        return admin;
    }
}
