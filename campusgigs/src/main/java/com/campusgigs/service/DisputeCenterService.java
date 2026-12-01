package com.campusgigs.service;

import com.campusgigs.dao.DisputeViewRepository;
import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.AdminDisputeView;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.DisputeView;
import com.campusgigs.model.GigSummary;
import com.campusgigs.model.User;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * The client/freelancer side of disputes: opening one, listing your own, and asking an
 * administrator to step in. Money movement stays in {@link DisputeService}.
 */
public class DisputeCenterService {
    private final DisputeService disputes;
    private final DisputeViewRepository views;
    private final GigRepository gigs;
    private final UserRepository users;
    private final NotificationService notifications;

    public DisputeCenterService(DisputeService disputes, DisputeViewRepository views,
                                GigRepository gigs, UserRepository users,
                                NotificationService notifications) {
        this.disputes = Objects.requireNonNull(disputes);
        this.views = Objects.requireNonNull(views);
        this.gigs = Objects.requireNonNull(gigs);
        this.users = Objects.requireNonNull(users);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
    }

    public void open(int gigId, int userId, String reason) {
        disputes.raise(gigId, userId, reason == null ? null : reason.trim());
        GigSummary gig = gigs.findById(gigId).orElse(null);
        if (gig == null) return;
        String who = name(userId);
        Integer other = gig.clientId() == userId ? gig.assignedFreelancerId() : Integer.valueOf(gig.clientId());
        if (other != null) {
            notifications.notify(other, "DISPUTE_OPENED", who + " opened a dispute on “"
                    + gig.title() + "”. The payment is frozen until an admin resolves it.", gigId);
        }
        notifyAdmins("DISPUTE_OPENED", who + " opened a dispute on “" + gig.title() + "”", gigId);
    }

    public List<DisputeView> mine(int userId) {
        return views.findForUser(userId);
    }

    public void requestResolution(int disputeId, int userId, String note) {
        DisputeView dispute = views.findById(disputeId)
                .orElseThrow(() -> new NoSuchElementException("Dispute not found"));
        boolean involved = dispute.clientId() == userId
                || (dispute.freelancerId() != null && dispute.freelancerId() == userId);
        if (!involved) throw new SecurityException("Only people in this dispute can ask for a resolution");
        if (!"OPEN".equals(dispute.status())) throw new IllegalStateException("This dispute is already resolved");
        String extra = note == null || note.isBlank() ? "" : ": " + note.trim();
        if (extra.length() > 160) extra = extra.substring(0, 157) + "...";
        notifyAdmins("DISPUTE_ESCALATED", name(userId) + " asked an admin to resolve the dispute on “"
                + dispute.gigTitle() + "”" + extra, dispute.gigId());
    }

    /** Called after an admin resolves a dispute so both sides hear about it. */
    public void resolved(int disputeId) {
        views.findById(disputeId).ifPresent(d -> {
            String message = "An admin resolved the dispute on “" + d.gigTitle()
                    + "”" + outcome(d) + ". See Disputes for details.";
            notifications.notify(d.clientId(), "DISPUTE_RESOLVED", message, d.gigId());
            if (d.freelancerId() != null) {
                notifications.notify(d.freelancerId(), "DISPUTE_RESOLVED", message, d.gigId());
            }
        });
    }

    /* ---------- Administrator side ---------- */

    /** status: OPEN for the queue, RESOLVED for the history. */
    public List<AdminDisputeView> adminList(String status) {
        return views.findForAdmin("RESOLVED".equals(status) ? "RESOLVED" : "OPEN");
    }

    public AdminDisputeView adminDetails(int disputeId) {
        return views.findAdminById(disputeId)
                .orElseThrow(() -> new NoSuchElementException("Dispute not found"));
    }

    /**
     * The side that raised a dispute cannot be ruled against in full: a client's dispute can be
     * refunded or split, a freelancer's dispute can be released or split.
     */
    public void requireAllowedResolution(int disputeId, String type) {
        AdminDisputeView dispute = adminDetails(disputeId);
        if (!"OPEN".equals(dispute.status())) throw new IllegalStateException("This dispute is already resolved");
        String code = type == null ? "" : type.trim().toUpperCase(Locale.ROOT);
        if (!dispute.allowedResolutions().contains(code)) {
            String who = "CLIENT".equals(dispute.raisedByRole()) ? "the client"
                    : "FREELANCER".equals(dispute.raisedByRole()) ? "the freelancer" : "an admin";
            throw new IllegalArgumentException("A " + code.toLowerCase(Locale.ROOT)
                    + " isn't available for a dispute raised by " + who + ". Choose "
                    + String.join(" or ", dispute.allowedResolutions().stream()
                            .map(s -> s.toLowerCase(Locale.ROOT)).toList()) + ".");
        }
    }

    private static String outcome(DisputeView d) {
        if (d.resolutionType() == null) return "";
        return switch (d.resolutionType()) {
            case "RELEASE" -> ": the payment was released to the freelancer";
            case "REFUND" -> ": the payment was refunded to the client";
            case "SPLIT" -> ": the payment was split (" + plain(d.freelancerAmount()) + " tokens to the freelancer, "
                    + plain(d.clientAmount()) + " to the client)";
            case "DISMISSED" -> ": the payment was unfrozen and the work continues";
            default -> "";
        };
    }

    private static String plain(java.math.BigDecimal value) {
        return value == null ? "0" : value.stripTrailingZeros().toPlainString();
    }

    private void notifyAdmins(String type, String message, int gigId) {
        for (User user : users.findAll()) {
            if (user instanceof Administrator && user.isActive()) {
                notifications.notify(user.getUserId(), type, message, gigId);
            }
        }
    }

    private String name(int userId) {
        User user = users.findById(userId);
        return user == null ? "Someone" : user.getFullName();
    }
}
