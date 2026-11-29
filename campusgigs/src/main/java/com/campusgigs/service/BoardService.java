package com.campusgigs.service;

import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.TaskCardRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.GigStatus;
import com.campusgigs.model.GigSummary;
import com.campusgigs.model.TaskCard;
import com.campusgigs.model.User;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

/**
 * Shared To do / Doing / Done board for a gig. Only the gig's client and its hired freelancer
 * can see it. Both can add and move cards; only a card's creator can remove it.
 */
public class BoardService {
    public record Board(int gigId, String gigTitle, String gigStatus, boolean editable,
                        int currentUserId, List<TaskCard> cards) {}

    private static final Set<String> STATUSES = Set.of("TODO", "DOING", "DONE");
    private static final Set<GigStatus> EDITABLE = Set.of(GigStatus.IN_PROGRESS, GigStatus.SUBMITTED,
            GigStatus.DISPUTED);

    private final UserRepository users;
    private final GigRepository gigs;
    private final TaskCardRepository cards;
    private final NotificationService notifications;

    public BoardService(UserRepository users, GigRepository gigs, TaskCardRepository cards,
                        NotificationService notifications) {
        this.users = Objects.requireNonNull(users);
        this.gigs = Objects.requireNonNull(gigs);
        this.cards = Objects.requireNonNull(cards);
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
    }

    /** The agreement between client and hired freelancer, shown on the Payments tab. */
    public record Contract(int gigId, String title, String description, String clientName,
                           String clientEmail, String freelancerName, String freelancerEmail,
                           java.math.BigDecimal amount, java.time.LocalDateTime deadline,
                           String gigStatus, String paymentStatus, java.time.LocalDateTime createdAt) {}

    public Contract contract(int gigId, int userId) {
        GigSummary gig = requireParticipant(gigId, userId);
        User client = users.findById(gig.clientId());
        User freelancer = users.findById(gig.assignedFreelancerId());
        String payment = switch (gig.status()) {
            case COMPLETED -> "PAID";
            case DISPUTED -> "FROZEN";
            case CANCELLED -> "REFUNDED";
            default -> "AWAITING_PAYMENT";
        };
        return new Contract(gig.gigId(), gig.title(), gig.description(),
                client == null ? "Client" : client.getFullName(), client == null ? null : client.getEmail(),
                freelancer == null ? "Freelancer" : freelancer.getFullName(),
                freelancer == null ? null : freelancer.getEmail(), gig.budget(), gig.deadline(),
                gig.status().name(), payment, gig.createdAt());
    }

    public Board board(int gigId, int userId) {
        GigSummary gig = requireParticipant(gigId, userId);
        return new Board(gig.gigId(), gig.title(), gig.status().name(),
                EDITABLE.contains(gig.status()), userId, cards.findByGig(gigId));
    }

    public int addCard(int gigId, int userId, String title) {
        GigSummary gig = requireEditable(gigId, userId);
        String clean = title == null ? "" : title.trim();
        if (clean.isEmpty()) throw new IllegalArgumentException("Card text is required");
        if (clean.length() > 200) throw new IllegalArgumentException("Card text cannot exceed 200 characters");
        int id = cards.create(gigId, clean, userId);
        User author = users.findById(userId);
        int other = userId == gig.clientId() ? gig.assignedFreelancerId() : gig.clientId();
        notifications.notify(other, "BOARD_CARD", (author == null ? "Someone" : author.getFullName())
                + " added “" + clean + "” to the board for “" + gig.title() + "”", gigId);
        return id;
    }

    public void moveCard(int gigId, int cardId, int userId, String status) {
        requireEditable(gigId, userId);
        String target = status == null ? "" : status.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STATUSES.contains(target)) throw new IllegalArgumentException("Status must be TODO, DOING or DONE");
        if (!cards.move(cardId, gigId, target)) throw new NoSuchElementException("Card not found");
    }

    public void removeCard(int gigId, int cardId, int userId) {
        requireEditable(gigId, userId);
        TaskCard card = cards.findById(cardId).filter(c -> c.gigId() == gigId)
                .orElseThrow(() -> new NoSuchElementException("Card not found"));
        if (card.createdBy() != userId) {
            throw new SecurityException("Only the person who added this card can remove it");
        }
        if (!cards.delete(cardId, gigId, userId)) throw new NoSuchElementException("Card not found");
    }

    private GigSummary requireParticipant(int gigId, int userId) {
        GigSummary gig = gigs.findById(gigId).orElseThrow(() -> new NoSuchElementException("Gig not found"));
        boolean client = gig.clientId() == userId;
        boolean freelancer = gig.assignedFreelancerId() != null && gig.assignedFreelancerId() == userId;
        if (!client && !freelancer) throw new SecurityException("Only the client and hired freelancer can see this board");
        if (gig.assignedFreelancerId() == null) throw new IllegalStateException("The board opens once a freelancer is hired");
        return gig;
    }

    private GigSummary requireEditable(int gigId, int userId) {
        GigSummary gig = requireParticipant(gigId, userId);
        if (!EDITABLE.contains(gig.status())) throw new IllegalStateException("This board is read-only now");
        return gig;
    }
}
