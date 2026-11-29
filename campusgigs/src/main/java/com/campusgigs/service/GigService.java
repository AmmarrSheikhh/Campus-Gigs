package com.campusgigs.service;

import com.campusgigs.dao.ApplicationRepository;
import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.HireRequestRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

public final class GigService {
    public record GigPage(List<GigSummary> items, int page, int pageSize,
                          long totalItems, long totalPages) {}

    private static final BigDecimal MAX_BUDGET = new BigDecimal("9999999999.99");
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_TITLE_LENGTH = 160;
    private static final int MAX_COVER_NOTE_LENGTH = 4000;

    private final UserRepository users;
    private final GigRepository gigs;
    private final ApplicationRepository applications;
    private final EscrowPaymentService escrow;
    private final NotificationService notifications;
    private final HireRequestRepository hireRequests;

    public GigService(UserRepository users, GigRepository gigs,
                      ApplicationRepository applications, EscrowPaymentService escrow) {
        this(users, gigs, applications, escrow, NotificationService.disabled(), null);
    }

    public GigService(UserRepository users, GigRepository gigs,
                      ApplicationRepository applications, EscrowPaymentService escrow,
                      NotificationService notifications, HireRequestRepository hireRequests) {
        this.users = users;
        this.gigs = gigs;
        this.applications = applications;
        this.escrow = escrow;
        this.notifications = notifications == null ? NotificationService.disabled() : notifications;
        this.hireRequests = hireRequests;
    }

    public int create(CreateGigCommand command) {
        if (command == null) throw new IllegalArgumentException("Gig details are required");
        requireClient(command.clientId());
        String title = validateTitle(command.title());
        BigDecimal budget = validateBudget(command.budget());
        LocalDateTime deadline = validateDeadline(command.deadline());
        List<Integer> skillIds = validateSkillIds(command.skillIds());
        CreateGigCommand validated = new CreateGigCommand(command.clientId(), title,
                command.description(), budget, deadline, skillIds);
        return escrow.createGig(validated);
    }

    public GigSummary get(int gigId) {
        return requireGig(gigId);
    }

    public List<GigSummary> mine(int userId) {
        User user = users.findById(userId);
        if (user == null || !user.isActive()
                || (!(user instanceof Client) && !(user instanceof Freelancer))) {
            throw new SecurityException("Client or freelancer access required");
        }
        return gigs.findByUser(userId);
    }

    public GigPage browse(GigFilter filter, int page, int pageSize) {
        GigFilter validFilter = validateFilter(filter);
        if (page < 1) throw new IllegalArgumentException("Page must be at least 1");
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException("Page size must be between 1 and " + MAX_PAGE_SIZE);
        }
        int offset;
        try {
            offset = Math.multiplyExact(page - 1, pageSize);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Page number is too large", ex);
        }
        long total = gigs.countOpen(validFilter);
        List<GigSummary> items = gigs.findOpen(validFilter, offset, pageSize);
        long pages = total == 0 ? 0 : (total + pageSize - 1) / pageSize;
        return new GigPage(items, page, pageSize, total, pages);
    }

    public void update(int gigId, int clientId, GigUpdateCommand command) {
        requireClient(clientId);
        if (command == null) throw new IllegalArgumentException("Gig update is required");
        GigSummary gig = requireOwnedOpenGig(gigId, clientId);
        GigUpdateCommand validated = new GigUpdateCommand(validateTitle(command.title()),
                command.description(), validateDeadline(command.deadline()),
                validateSkillIds(command.skillIds()));
        gigs.updateOpen(gigId, clientId, validated);
    }

    public void cancel(int gigId, int clientId) {
        requireClient(clientId);
        GigSummary gig = requireOwnedOpenGig(gigId, clientId);
        requireTransition(gig.status(), GigStatus.CANCELLED);
        escrow.cancel(gigId, clientId);
    }

    public void apply(int gigId, int freelancerId, String coverNote, BigDecimal proposedBid) {
        User freelancer = requireFreelancer(freelancerId);
        GigSummary gig = requireGig(gigId);
        if (gig.status() != GigStatus.OPEN) {
            throw new IllegalStateException("Applications are closed for this gig");
        }
        if (gig.clientId() == freelancerId) {
            throw new SecurityException("A client cannot apply to their own gig");
        }
        String note = validateCoverNote(coverNote);
        BigDecimal bid = validateBid(proposedBid);
        if (applications.findByGigAndFreelancer(gigId, freelancerId).isPresent()) {
            throw new IllegalStateException("You have already applied to this gig");
        }
        applications.save(gigId, freelancerId, note, bid);
        notifications.notify(gig.clientId(), "NEW_APPLICATION",
                freelancer.getFullName() + " applied to “" + gig.title() + "”", gigId);
    }

    public List<ApplicationSummary> applicationsFor(int gigId, int clientId) {
        requireClient(clientId);
        GigSummary gig = requireGig(gigId);
        if (gig.clientId() != clientId) {
            throw new SecurityException("Only the gig owner can review applications");
        }
        return applications.findByGig(gigId);
    }

    public void hire(int gigId, int clientId, int applicationId) {
        requireClient(clientId);
        GigSummary gig = requireOwnedOpenGig(gigId, clientId);
        requireTransition(gig.status(), GigStatus.IN_PROGRESS);
        ApplicationSummary application = applications.findById(applicationId)
                .orElseThrow(() -> new NoSuchElementException("Application not found"));
        if (application.gigId() != gigId || application.status() != ApplicationStatus.PENDING) {
            throw new IllegalStateException("Application is no longer available for this gig");
        }
        gigs.hire(gigId, clientId, applicationId);
        notifications.notify(application.freelancerId(), "HIRED",
                "You were hired for “" + gig.title() + "”. It's now in Active quest.", gigId);
    }

    /* ---------- Hire requests (client invites a freelancer from the talent list) ---------- */

    public int requestHire(int gigId, int clientId, int freelancerId) {
        User client = requireClient(clientId);
        GigSummary gig = requireOwnedOpenGig(gigId, clientId);
        requireFreelancer(freelancerId);
        int requestId = requireHireRequests().create(gigId, clientId, freelancerId);
        notifications.notify(freelancerId, "HIRE_REQUEST", client.getFullName()
                + " wants to hire you for “" + gig.title() + "”", gigId);
        return requestId;
    }

    public List<HireRequest> pendingHireRequests(int freelancerId) {
        requireFreelancer(freelancerId);
        return requireHireRequests().findPendingForFreelancer(freelancerId);
    }

    public void respondToHireRequest(int requestId, int freelancerId, boolean accept) {
        User freelancer = requireFreelancer(freelancerId);
        HireRequestRepository requests = requireHireRequests();
        HireRequest request = requests.findById(requestId)
                .filter(r -> r.freelancerId() == freelancerId)
                .orElseThrow(() -> new NoSuchElementException("Hire request not found"));
        if (!"PENDING".equals(request.status())) {
            throw new IllegalStateException("This hire request was already answered");
        }
        if (!accept) {
            requests.resolve(requestId, "DECLINED");
            notifications.notify(request.clientId(), "HIRE_DECLINED", freelancer.getFullName()
                    + " declined your request for “" + request.gigTitle() + "”", request.gigId());
            return;
        }
        GigSummary gig = requireGig(request.gigId());
        if (gig.status() != GigStatus.OPEN || gig.clientId() != request.clientId()) {
            requests.resolve(requestId, "CLOSED");
            throw new IllegalStateException("This gig is no longer available");
        }
        if (applications.findByGigAndFreelancer(gig.gigId(), freelancerId).isEmpty()) {
            applications.save(gig.gigId(), freelancerId, "Accepted a hire request from the client", null);
        }
        ApplicationSummary application = applications.findByGigAndFreelancer(gig.gigId(), freelancerId)
                .orElseThrow(() -> new IllegalStateException("Unable to record the hire"));
        gigs.hire(gig.gigId(), request.clientId(), application.applicationId());
        requests.resolve(requestId, "ACCEPTED");
        requests.closeOthers(gig.gigId(), requestId);
        notifications.notify(request.clientId(), "HIRE_ACCEPTED", freelancer.getFullName()
                + " accepted your request for “" + gig.title() + "”. Work has started.", gig.gigId());
    }

    private HireRequestRepository requireHireRequests() {
        if (hireRequests == null) throw new IllegalStateException("Hire requests are not available");
        return hireRequests;
    }

    public void submit(int gigId, int freelancerId, String notes) {
        User freelancer = requireFreelancer(freelancerId);
        GigSummary gig = requireGig(gigId);
        if (!Integer.valueOf(freelancerId).equals(gig.assignedFreelancerId())) {
            throw new SecurityException("Only the assigned freelancer can submit work");
        }
        requireTransition(gig.status(), GigStatus.SUBMITTED);
        if (notes == null || notes.isBlank()) {
            throw new IllegalArgumentException("Submission notes are required");
        }
        gigs.submitWork(gigId, freelancerId, notes.trim());
        notifications.notify(gig.clientId(), "WORK_SUBMITTED", freelancer.getFullName()
                + " submitted work for “" + gig.title() + "”. Review it to release payment.", gigId);
    }

    public void approve(int gigId, int clientId) {
        requireClient(clientId);
        GigSummary gig = requireGig(gigId);
        if (gig.clientId() != clientId) {
            throw new SecurityException("Only the gig owner can approve work");
        }
        requireTransition(gig.status(), GigStatus.COMPLETED);
        escrow.approve(gigId, clientId);
        if (gig.assignedFreelancerId() != null) {
            notifications.notify(gig.assignedFreelancerId(), "WORK_APPROVED", "“" + gig.title()
                    + "” was approved. " + gig.budget().toPlainString() + " tokens were released to you.", gigId);
        }
    }

    private User requireClient(int userId) {
        User user = users.findById(userId);
        if (!(user instanceof Client) || !user.isActive()) {
            throw new SecurityException("Active client account required");
        }
        return user;
    }

    private User requireFreelancer(int userId) {
        User user = users.findById(userId);
        if (!(user instanceof Freelancer) || !user.isActive()) {
            throw new SecurityException("Active freelancer account required");
        }
        return user;
    }

    private GigSummary requireGig(int gigId) {
        return gigs.findById(gigId)
                .orElseThrow(() -> new NoSuchElementException("Gig not found"));
    }

    private GigSummary requireOwnedOpenGig(int gigId, int clientId) {
        GigSummary gig = requireGig(gigId);
        if (gig.clientId() != clientId) {
            throw new SecurityException("Only the gig owner can change this gig");
        }
        if (gig.status() != GigStatus.OPEN) {
            throw new IllegalStateException("Only open gigs can be changed");
        }
        return gig;
    }

    private static void requireTransition(GigStatus current, GigStatus target) {
        if (!current.canTransitionTo(target)) {
            throw new IllegalStateException("Gig cannot transition from " + current + " to " + target);
        }
    }

    private static String validateTitle(String title) {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Gig title is required");
        String clean = title.trim();
        if (clean.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("Gig title cannot exceed " + MAX_TITLE_LENGTH + " characters");
        }
        return clean;
    }

    private static BigDecimal validateBudget(BigDecimal budget) {
        if (budget == null || budget.compareTo(BigDecimal.ZERO) <= 0
                || budget.compareTo(MAX_BUDGET) > 0) {
            throw new IllegalArgumentException("Budget must be between 0.01 and 9999999999.99");
        }
        return normalizeMoney(budget, "Budget");
    }

    private static BigDecimal validateBid(BigDecimal bid) {
        if (bid == null) return null;
        if (bid.compareTo(BigDecimal.ZERO) <= 0 || bid.compareTo(MAX_BUDGET) > 0) {
            throw new IllegalArgumentException("Optional bid must be positive and fit the money limit");
        }
        return normalizeMoney(bid, "Bid");
    }

    private static BigDecimal normalizeMoney(BigDecimal amount, String label) {
        try {
            return amount.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException(label + " can have at most two decimal places", ex);
        }
    }

    private static LocalDateTime validateDeadline(LocalDateTime deadline) {
        if (deadline == null || !deadline.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Deadline must be in the future");
        }
        return deadline;
    }

    private static List<Integer> validateSkillIds(List<Integer> skillIds) {
        if (skillIds == null || skillIds.isEmpty()) return List.of();
        LinkedHashSet<Integer> unique = new LinkedHashSet<>();
        for (Integer id : skillIds) {
            if (id == null || id <= 0) throw new IllegalArgumentException("Skill ids must be positive");
            unique.add(id);
        }
        return List.copyOf(unique);
    }

    private static String validateCoverNote(String coverNote) {
        if (coverNote == null || coverNote.isBlank()) {
            throw new IllegalArgumentException("Cover note is required");
        }
        String note = coverNote.trim();
        if (note.length() > MAX_COVER_NOTE_LENGTH) {
            throw new IllegalArgumentException(
                    "Cover note cannot exceed " + MAX_COVER_NOTE_LENGTH + " characters");
        }
        return note;
    }

    private static GigFilter validateFilter(GigFilter filter) {
        GigFilter actual = Optional.ofNullable(filter)
                .orElse(new GigFilter(null, null, null, null));
        if (actual.skillId() != null && actual.skillId() <= 0) {
            throw new IllegalArgumentException("Skill id must be positive");
        }
        if (actual.minBudget() != null && actual.minBudget().signum() < 0
                || actual.maxBudget() != null && actual.maxBudget().signum() < 0) {
            throw new IllegalArgumentException("Budget filters cannot be negative");
        }
        if (actual.minBudget() != null && actual.maxBudget() != null
                && actual.minBudget().compareTo(actual.maxBudget()) > 0) {
            throw new IllegalArgumentException("Minimum budget cannot exceed maximum budget");
        }
        String search = actual.search() == null || actual.search().isBlank() ? null
                : actual.search().trim();
        if (search != null && search.length() > 100) {
            throw new IllegalArgumentException("Search text cannot exceed 100 characters");
        }
        String sort = actual.sort() == null || actual.sort().isBlank() ? "deadline" : actual.sort();
        if (!List.of("deadline", "newest", "budget_desc", "budget_asc").contains(sort)) {
            throw new IllegalArgumentException("Unknown sort option");
        }
        return new GigFilter(actual.skillId(),
                actual.minBudget() == null ? null : normalizeMoney(actual.minBudget(), "Minimum budget"),
                actual.maxBudget() == null ? null : normalizeMoney(actual.maxBudget(), "Maximum budget"),
                actual.deadlineBefore(), search, sort);
    }
}
