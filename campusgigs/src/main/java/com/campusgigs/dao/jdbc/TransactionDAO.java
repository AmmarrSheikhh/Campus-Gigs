package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.TransactionRepository;
import com.campusgigs.model.StatusChangeResult;
import com.campusgigs.model.TransactionDetails;
import com.campusgigs.model.TransactionDetails.Movement;
import com.campusgigs.model.TransactionDetails.StatusChange;
import com.campusgigs.model.TransactionView;
import com.campusgigs.util.JDBCConnectionManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

public final class TransactionDAO implements TransactionRepository {
    private static final Set<String> STATUSES = Set.of("HELD", "FROZEN", "RELEASED", "REFUNDED", "SPLIT");

    private static final String BASE = """
            SELECT e.transaction_id, e.gig_id, g.title, CAST(g.status AS VARCHAR(20)) AS gig_status,
                   g.description, g.deadline, g.client_id, c.full_name AS client_name,
                   g.assigned_freelancer_id, f.full_name AS freelancer_name,
                   e.amount_tokens, e.status, e.created_at, e.updated_at,
                   (SELECT MIN(d.dispute_id) FROM DISPUTES d
                    WHERE d.gig_id = e.gig_id AND d.status = 'OPEN') AS open_dispute_id
            FROM ESCROW_TRANSACTIONS e
            JOIN GIGS g ON g.gig_id = e.gig_id
            JOIN USERS c ON c.user_id = g.client_id
            LEFT JOIN USERS f ON f.user_id = g.assigned_freelancer_id
            """;
    private static final String LIST = BASE + """
            WHERE (? = 'ALL' OR e.status = ?)
              AND (? = '' OR LOWER(g.title) LIKE ? OR LOWER(c.full_name) LIKE ?
                   OR LOWER(COALESCE(f.full_name, '')) LIKE ? OR CAST(e.transaction_id AS VARCHAR(12)) = ?)
            ORDER BY e.updated_at DESC, e.transaction_id DESC
            LIMIT ?
            """;
    private static final String BY_ID = BASE + " WHERE e.transaction_id = ?";
    private static final String MOVEMENTS = """
            SELECT l.entry_id, l.user_id, u.full_name, l.type, l.amount, l.created_at
            FROM LEDGER_ENTRIES l
            LEFT JOIN USERS u ON u.user_id = l.user_id
            WHERE l.gig_id = ?
            ORDER BY l.created_at ASC, l.entry_id ASC
            """;
    private static final String CHANGES = """
            SELECT c.from_status, c.to_status, u.full_name, c.reason, c.created_at
            FROM ESCROW_STATUS_CHANGES c
            LEFT JOIN USERS u ON u.user_id = c.admin_id
            WHERE c.transaction_id = ?
            ORDER BY c.created_at ASC, c.change_id ASC
            """;

    private static final String LOCK_ESCROW =
            "SELECT gig_id, status, amount_tokens FROM ESCROW_TRANSACTIONS WHERE transaction_id = ? FOR UPDATE";
    private static final String LOCK_GIG = """
            SELECT title, CAST(status AS VARCHAR(20)) AS gig_status, client_id, assigned_freelancer_id, submission_notes
            FROM GIGS WHERE gig_id = ? FOR UPDATE
            """;
    private static final String SET_ESCROW = """
            UPDATE ESCROW_TRANSACTIONS SET status = ?, updated_at = ?
            WHERE transaction_id = ? AND status = ?
            """;
    private static final String SET_ESCROW_FREELANCER =
            "UPDATE ESCROW_TRANSACTIONS SET freelancer_id = ? WHERE transaction_id = ?";
    private static final String COMPLETE_GIG = """
            UPDATE GIGS SET status = 'COMPLETED' WHERE gig_id = ? AND status IN ('IN_PROGRESS','SUBMITTED')
            """;
    private static final String CANCEL_GIG = """
            UPDATE GIGS SET status = 'CANCELLED' WHERE gig_id = ? AND status IN ('OPEN','IN_PROGRESS','SUBMITTED')
            """;
    private static final String DISPUTE_GIG = """
            UPDATE GIGS SET status = 'DISPUTED' WHERE gig_id = ? AND status IN ('IN_PROGRESS','SUBMITTED')
            """;
    private static final String UNDISPUTE_GIG =
            "UPDATE GIGS SET status = ? WHERE gig_id = ? AND status = 'DISPUTED'";
    private static final String CREDIT =
            "UPDATE USERS SET token_balance = token_balance + ? WHERE user_id = ?";
    private static final String LEDGER = """
            INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at)
            VALUES (?, ?, ?, ?, NULL, ?)
            """;
    private static final String REJECT_APPLICATIONS =
            "UPDATE GIG_APPLICATIONS SET status = 'REJECTED' WHERE gig_id = ? AND status = 'PENDING'";
    private static final String CLOSE_HIRE_REQUESTS =
            "UPDATE HIRE_REQUESTS SET status = 'CLOSED' WHERE gig_id = ? AND status = 'PENDING'";
    private static final String OPEN_ADMIN_DISPUTE = """
            INSERT INTO DISPUTES (gig_id, raised_by_user_id, reason, status, created_at)
            VALUES (?, ?, ?, 'OPEN', ?)
            """;
    private static final String DISMISS_DISPUTES = """
            UPDATE DISPUTES SET status = 'RESOLVED', resolution_type = 'DISMISSED', freelancer_amount = 0,
                   client_amount = 0, resolution_notes = ?, resolved_by_admin_id = ?, resolved_at = ?
            WHERE gig_id = ? AND status = 'OPEN'
            """;
    private static final String AUDIT = """
            INSERT INTO ESCROW_STATUS_CHANGES (transaction_id, from_status, to_status, admin_id, reason, created_at)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    private final Supplier<Connection> connections;

    public TransactionDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public TransactionDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public List<TransactionView> list(String status, String query, int limit) {
        String filter = status == null || status.isBlank() ? "ALL" : status.trim().toUpperCase(Locale.ROOT);
        if (!"ALL".equals(filter) && !STATUSES.contains(filter)) {
            throw new IllegalArgumentException("Unknown transaction status");
        }
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT).replace("#", "");
        String like = "%" + q.replace("%", "").replace("_", "") + "%";
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(LIST)) {
            statement.setString(1, filter);
            statement.setString(2, filter);
            statement.setString(3, q);
            statement.setString(4, like);
            statement.setString(5, like);
            statement.setString(6, like);
            statement.setString(7, q);
            statement.setInt(8, limit);
            List<TransactionView> rows = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) rows.add(view(r));
            }
            return rows;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load transactions", ex);
        }
    }

    @Override
    public Optional<TransactionDetails> details(int transactionId) {
        try (Connection connection = connections.get()) {
            TransactionView view;
            String description;
            LocalDateTime deadline;
            try (PreparedStatement statement = connection.prepareStatement(BY_ID)) {
                statement.setInt(1, transactionId);
                try (ResultSet r = statement.executeQuery()) {
                    if (!r.next()) return Optional.empty();
                    view = view(r);
                    description = r.getString("description");
                    deadline = time(r, "deadline");
                }
            }
            List<Movement> movements = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(MOVEMENTS)) {
                statement.setInt(1, view.gigId());
                try (ResultSet r = statement.executeQuery()) {
                    while (r.next()) {
                        movements.add(new Movement(r.getInt("entry_id"), r.getInt("user_id"),
                                r.getString("full_name"), r.getString("type"), r.getBigDecimal("amount"),
                                time(r, "created_at")));
                    }
                }
            }
            List<StatusChange> changes = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(CHANGES)) {
                statement.setInt(1, transactionId);
                try (ResultSet r = statement.executeQuery()) {
                    while (r.next()) {
                        changes.add(new StatusChange(r.getString("from_status"), r.getString("to_status"),
                                r.getString("full_name"), r.getString("reason"), time(r, "created_at")));
                    }
                }
            }
            return Optional.of(new TransactionDetails(view, description, deadline, movements, changes));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load the transaction", ex);
        }
    }

    @Override
    public StatusChangeResult changeStatus(int transactionId, int adminId, String toStatus, String reason) {
        String target = toStatus == null ? "" : toStatus.trim().toUpperCase(Locale.ROOT);
        try (Connection connection = connections.get()) {
            connection.setAutoCommit(false);
            try {
                StatusChangeResult result = change(connection, transactionId, adminId, target, reason);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("The status could not be changed. Nothing was changed.", ex);
        }
    }

    private StatusChangeResult change(Connection connection, int transactionId, int adminId,
                                      String target, String reason) throws SQLException {
        int gigId;
        String from;
        BigDecimal amount;
        try (PreparedStatement lock = connection.prepareStatement(LOCK_ESCROW)) {
            lock.setInt(1, transactionId);
            try (ResultSet r = lock.executeQuery()) {
                if (!r.next()) throw new NoSuchElementException("Transaction not found");
                gigId = r.getInt("gig_id");
                from = r.getString("status");
                amount = r.getBigDecimal("amount_tokens").setScale(2, RoundingMode.HALF_UP);
            }
        }
        String title;
        String gigStatus;
        int clientId;
        Integer freelancerId;
        boolean submitted;
        try (PreparedStatement lock = connection.prepareStatement(LOCK_GIG)) {
            lock.setInt(1, gigId);
            try (ResultSet r = lock.executeQuery()) {
                if (!r.next()) throw new NoSuchElementException("Gig not found");
                title = r.getString("title");
                gigStatus = r.getString("gig_status");
                clientId = r.getInt("client_id");
                int freelancer = r.getInt("assigned_freelancer_id");
                freelancerId = r.wasNull() ? null : freelancer;
                String notes = r.getString("submission_notes");
                submitted = notes != null && !notes.isBlank();
            }
        }
        List<String> allowed = TransactionView.allowedFrom(from, gigStatus, freelancerId);
        if (!allowed.contains(target)) throw new IllegalStateException(refusal(from, target, allowed));

        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        require(update(connection, SET_ESCROW, target, now, transactionId, from),
                "The transaction changed while you were editing it. Refresh and try again.");
        switch (target) {
            case "RELEASED" -> {
                update(connection, SET_ESCROW_FREELANCER, freelancerId, transactionId);
                require(update(connection, COMPLETE_GIG, gigId), "The gig is no longer in progress");
                require(update(connection, CREDIT, amount, freelancerId), "The freelancer could not be paid");
                update(connection, LEDGER, freelancerId, gigId, "RELEASE", amount, now);
            }
            case "REFUNDED" -> {
                require(update(connection, CANCEL_GIG, gigId), "The gig can no longer be cancelled");
                require(update(connection, CREDIT, amount, clientId), "The client could not be refunded");
                update(connection, LEDGER, clientId, gigId, "REFUND", amount, now);
                update(connection, REJECT_APPLICATIONS, gigId);
                update(connection, CLOSE_HIRE_REQUESTS, gigId);
            }
            case "FROZEN" -> {
                require(update(connection, DISPUTE_GIG, gigId), "The gig is no longer in progress");
                update(connection, OPEN_ADMIN_DISPUTE, gigId, adminId,
                        "Frozen by an administrator: " + reason, now);
            }
            case "HELD" -> {
                require(update(connection, UNDISPUTE_GIG, submitted ? "SUBMITTED" : "IN_PROGRESS", gigId),
                        "The gig is no longer disputed");
                update(connection, DISMISS_DISPUTES, "Payment unfrozen by an administrator: " + reason,
                        adminId, now, gigId);
            }
            default -> throw new IllegalArgumentException("Unknown status");
        }
        update(connection, AUDIT, transactionId, from, target, adminId, reason, now);
        return new StatusChangeResult(transactionId, gigId, title, clientId, freelancerId, from, target, amount);
    }

    private static String refusal(String from, String target, List<String> allowed) {
        if (Set.of("RELEASED", "REFUNDED", "SPLIT").contains(from)) {
            return "This payment is already settled (" + from.toLowerCase(Locale.ROOT)
                    + "), so its tokens are in someone's wallet and the status can't be changed.";
        }
        if (allowed.isEmpty()) return "This transaction's status can't be changed right now.";
        return "A " + from.toLowerCase(Locale.ROOT) + " payment can only be changed to "
                + String.join(" or ", allowed.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList())
                + (target.isEmpty() ? "" : ", not " + target.toLowerCase(Locale.ROOT)) + ".";
    }

    private static TransactionView view(ResultSet r) throws SQLException {
        int freelancer = r.getInt("assigned_freelancer_id");
        Integer freelancerId = r.wasNull() ? null : freelancer;
        int dispute = r.getInt("open_dispute_id");
        Integer disputeId = r.wasNull() ? null : dispute;
        String status = r.getString("status");
        String gigStatus = r.getString("gig_status");
        return new TransactionView(r.getInt("transaction_id"), r.getInt("gig_id"), r.getString("title"),
                gigStatus, r.getInt("client_id"), r.getString("client_name"), freelancerId,
                r.getString("freelancer_name"), r.getBigDecimal("amount_tokens"), status,
                time(r, "created_at"), time(r, "updated_at"), disputeId,
                TransactionView.allowedFrom(status, gigStatus, freelancerId));
    }

    private static int update(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) statement.setObject(i + 1, parameters[i]);
            return statement.executeUpdate();
        }
    }

    private static void require(int rows, String message) {
        if (rows != 1) throw new IllegalStateException(message);
    }

    private static LocalDateTime time(ResultSet r, String column) throws SQLException {
        Timestamp value = r.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
