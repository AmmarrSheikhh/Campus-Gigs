package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.AdminRepository;
import com.campusgigs.model.AdminGigView;
import com.campusgigs.model.RemovedGig;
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
import java.util.Set;
import java.util.function.Supplier;

public final class AdminDAO implements AdminRepository {
    private static final Set<String> STATUSES =
            Set.of("OPEN", "IN_PROGRESS", "SUBMITTED", "DISPUTED", "COMPLETED", "CANCELLED");

    private static final String LIST_GIGS = """
            SELECT g.gig_id, g.title, g.description, g.budget_tokens, g.deadline, g.status, g.created_at,
                   g.client_id, c.full_name AS client_name,
                   g.assigned_freelancer_id, f.full_name AS freelancer_name,
                   (SELECT COUNT(*) FROM GIG_APPLICATIONS a WHERE a.gig_id = g.gig_id) AS application_count
            FROM GIGS g
            JOIN USERS c ON c.user_id = g.client_id
            LEFT JOIN USERS f ON f.user_id = g.assigned_freelancer_id
            WHERE (? = 'ALL'
                   OR (? = 'ACTIVE' AND g.status IN ('OPEN','IN_PROGRESS','SUBMITTED','DISPUTED'))
                   OR CAST(g.status AS VARCHAR(20)) = ?)
              AND (? = '' OR LOWER(g.title) LIKE ? OR LOWER(c.full_name) LIKE ?
                   OR LOWER(COALESCE(f.full_name, '')) LIKE ?)
            ORDER BY g.created_at DESC, g.gig_id DESC
            LIMIT ?
            """;
    private static final String LOCK_GIG = """
            SELECT title, status, client_id, assigned_freelancer_id FROM GIGS WHERE gig_id = ? FOR UPDATE
            """;
    private static final String CANCEL_GIG =
            "UPDATE GIGS SET status = 'CANCELLED' WHERE gig_id = ? AND status = ?";
    private static final String REFUND_ESCROW = """
            UPDATE ESCROW_TRANSACTIONS SET status = 'REFUNDED', updated_at = ?
            WHERE gig_id = ? AND status = 'HELD'
            """;
    private static final String ESCROW_AMOUNT =
            "SELECT amount_tokens FROM ESCROW_TRANSACTIONS WHERE gig_id = ?";
    private static final String CREDIT_USER =
            "UPDATE USERS SET token_balance = token_balance + ? WHERE user_id = ?";
    private static final String REFUND_LEDGER = """
            INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at)
            VALUES (?, ?, 'REFUND', ?, NULL, ?)
            """;
    private static final String REJECT_GIG_APPLICATIONS =
            "UPDATE GIG_APPLICATIONS SET status = 'REJECTED' WHERE gig_id = ? AND status = 'PENDING'";
    private static final String CLOSE_GIG_HIRE_REQUESTS =
            "UPDATE HIRE_REQUESTS SET status = 'CLOSED' WHERE gig_id = ? AND status = 'PENDING'";

    private static final String LOCK_USER =
            "SELECT account_status FROM USERS WHERE user_id = ? FOR UPDATE";
    private static final String ACTIVE_GIGS = """
            SELECT COUNT(*) FROM GIGS
            WHERE (client_id = ? OR assigned_freelancer_id = ?)
              AND status IN ('OPEN','IN_PROGRESS','SUBMITTED','DISPUTED')
            """;
    /** Rows that must survive for other people's history (each ? is the user id). */
    private static final String HISTORY = """
            SELECT (SELECT COUNT(*) FROM GIGS WHERE client_id = ? OR assigned_freelancer_id = ?)
                 + (SELECT COUNT(*) FROM GIG_APPLICATIONS WHERE freelancer_id = ?)
                 + (SELECT COUNT(*) FROM REVIEWS WHERE client_id = ? OR freelancer_id = ?)
                 + (SELECT COUNT(*) FROM CLIENT_REVIEWS WHERE client_id = ? OR freelancer_id = ?)
                 + (SELECT COUNT(*) FROM HIRE_REQUESTS WHERE client_id = ? OR freelancer_id = ?)
                 + (SELECT COUNT(*) FROM TASK_CARDS WHERE created_by = ?)
                 + (SELECT COUNT(*) FROM ESCROW_TRANSACTIONS WHERE client_id = ? OR freelancer_id = ?)
                 + (SELECT COUNT(*) FROM LEDGER_ENTRIES WHERE user_id = ?)
                 + (SELECT COUNT(*) FROM DISPUTES WHERE raised_by_user_id = ? OR resolved_by_admin_id = ?)
                 + (SELECT COUNT(*) FROM ESCROW_STATUS_CHANGES WHERE admin_id = ?)
                 + (SELECT COUNT(*) FROM TOKEN_REQUESTS WHERE user_id = ? OR admin_id = ?)
                 + (SELECT COUNT(*) FROM WALLET_ADJUSTMENTS WHERE user_id = ? OR admin_id = ?)
            """;
    private static final int HISTORY_PARAMETERS = 20;
    private static final List<String> PERSONAL_DATA = List.of(
            "DELETE FROM PASSWORD_RESET_TOKENS WHERE user_id = ?",
            "DELETE FROM PROFILE_PHOTOS WHERE user_id = ?",
            "DELETE FROM FREELANCER_RESUMES WHERE freelancer_id = ?",
            "DELETE FROM PASSWORD_CHANGE_REQUESTS WHERE user_id = ?",
            "UPDATE TOKEN_REQUESTS SET status = 'REJECTED', admin_note = 'Account deleted' WHERE user_id = ? AND status = 'PENDING'",
            "DELETE FROM NOTIFICATIONS WHERE user_id = ?",
            "DELETE FROM PORTFOLIO_PROJECTS WHERE freelancer_id = ?",
            "DELETE FROM FREELANCER_SKILLS WHERE freelancer_id = ?",
            "UPDATE GIG_APPLICATIONS SET status = 'REJECTED' WHERE freelancer_id = ? AND status = 'PENDING'");
    private static final String DELETE_MESSAGES =
            "DELETE FROM MESSAGES WHERE sender_id = ? OR recipient_id = ?";
    private static final String CLOSE_USER_HIRE_REQUESTS = """
            UPDATE HIRE_REQUESTS SET status = 'CLOSED'
            WHERE (client_id = ? OR freelancer_id = ?) AND status = 'PENDING'
            """;
    private static final List<String> HARD_DELETE = List.of(
            "DELETE FROM CLIENT_PROFILES WHERE client_id = ?",
            "DELETE FROM FREELANCER_PROFILES WHERE freelancer_id = ?",
            "DELETE FROM ADMIN_PROFILES WHERE admin_id = ?",
            "DELETE FROM USERS WHERE user_id = ?");
    private static final String ANONYMISE_USER = """
            UPDATE USERS SET full_name = 'Deleted user', email = ?, password_hash = '!deleted',
                   account_status = 'DELETED'
            WHERE user_id = ?
            """;
    private static final List<String> ANONYMISE_PROFILES = List.of(
            "UPDATE FREELANCER_PROFILES SET bio = NULL, hourly_rate = 0 WHERE freelancer_id = ?",
            "UPDATE CLIENT_PROFILES SET department = NULL, campus_block = NULL WHERE client_id = ?");

    private final Supplier<Connection> connections;

    public AdminDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public AdminDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public List<AdminGigView> listGigs(String scope, String query, int limit) {
        String cleanScope = scope == null || scope.isBlank() ? "ACTIVE" : scope.trim().toUpperCase(Locale.ROOT);
        if (!"ALL".equals(cleanScope) && !"ACTIVE".equals(cleanScope) && !STATUSES.contains(cleanScope)) {
            throw new IllegalArgumentException("Unknown gig filter");
        }
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String like = "%" + q.replace("%", "").replace("_", "") + "%";
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(LIST_GIGS)) {
            statement.setString(1, cleanScope);
            statement.setString(2, cleanScope);
            statement.setString(3, cleanScope);
            statement.setString(4, q);
            statement.setString(5, like);
            statement.setString(6, like);
            statement.setString(7, like);
            statement.setInt(8, limit);
            List<AdminGigView> gigs = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) {
                    int freelancer = r.getInt("assigned_freelancer_id");
                    Integer freelancerId = r.wasNull() ? null : freelancer;
                    Timestamp deadline = r.getTimestamp("deadline");
                    Timestamp created = r.getTimestamp("created_at");
                    gigs.add(new AdminGigView(r.getInt("gig_id"), r.getString("title"),
                            r.getString("description"), r.getBigDecimal("budget_tokens"),
                            deadline == null ? null : deadline.toLocalDateTime(), r.getString("status"),
                            created == null ? null : created.toLocalDateTime(),
                            r.getInt("client_id"), r.getString("client_name"), freelancerId,
                            r.getString("freelancer_name"), r.getInt("application_count")));
                }
            }
            return gigs;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load gigs", ex);
        }
    }

    @Override
    public RemovedGig removeGig(int gigId) {
        return inTransaction(connection -> {
            String title;
            String status;
            int clientId;
            Integer freelancerId;
            try (PreparedStatement lock = connection.prepareStatement(LOCK_GIG)) {
                lock.setInt(1, gigId);
                try (ResultSet r = lock.executeQuery()) {
                    if (!r.next()) throw new NoSuchElementException("Gig not found");
                    title = r.getString("title");
                    status = r.getString("status");
                    clientId = r.getInt("client_id");
                    int freelancer = r.getInt("assigned_freelancer_id");
                    freelancerId = r.wasNull() ? null : freelancer;
                }
            }
            if ("DISPUTED".equals(status)) {
                throw new IllegalStateException("This gig is in dispute. Resolve it from Disputes so "
                        + "the frozen payment goes to the right person.");
            }
            if (!Set.of("OPEN", "IN_PROGRESS", "SUBMITTED").contains(status)) {
                throw new IllegalStateException("This gig is already "
                        + status.toLowerCase(Locale.ROOT).replace('_', ' ') + ".");
            }
            if (update(connection, CANCEL_GIG, gigId, status) != 1) {
                throw new IllegalStateException("The gig changed while it was being removed. Try again.");
            }
            BigDecimal refunded = BigDecimal.ZERO.setScale(2);
            LocalDateTime now = LocalDateTime.now();
            if (update(connection, REFUND_ESCROW, Timestamp.valueOf(now), gigId) == 1) {
                refunded = escrowAmount(connection, gigId);
                update(connection, CREDIT_USER, refunded, clientId);
                update(connection, REFUND_LEDGER, clientId, gigId, refunded, Timestamp.valueOf(now));
            }
            update(connection, REJECT_GIG_APPLICATIONS, gigId);
            update(connection, CLOSE_GIG_HIRE_REQUESTS, gigId);
            return new RemovedGig(gigId, title, clientId, freelancerId, refunded);
        });
    }

    @Override
    public Deletion deleteUser(int userId) {
        return inTransaction(connection -> {
            try (PreparedStatement lock = connection.prepareStatement(LOCK_USER)) {
                lock.setInt(1, userId);
                try (ResultSet r = lock.executeQuery()) {
                    if (!r.next()) throw new NoSuchElementException("User not found");
                    if ("DELETED".equals(r.getString(1))) {
                        throw new IllegalStateException("This account was already deleted");
                    }
                }
            }
            int active = count(connection, ACTIVE_GIGS, userId, 2);
            if (active > 0) {
                throw new IllegalStateException("This user still has " + active + " active gig"
                        + (active == 1 ? "" : "s") + ". Remove them from Gigs (or resolve their"
                        + " disputes) before deleting the account.");
            }
            for (String sql : PERSONAL_DATA) update(connection, sql, userId);
            update(connection, DELETE_MESSAGES, userId, userId);
            update(connection, CLOSE_USER_HIRE_REQUESTS, userId, userId);

            if (count(connection, HISTORY, userId, HISTORY_PARAMETERS) == 0) {
                for (String sql : HARD_DELETE) update(connection, sql, userId);
                return Deletion.DELETED;
            }
            update(connection, ANONYMISE_USER, "deleted-user-" + userId + "@campusgigs.invalid", userId);
            for (String sql : ANONYMISE_PROFILES) update(connection, sql, userId);
            return Deletion.ANONYMISED;
        });
    }

    @FunctionalInterface
    private interface Work<T> { T run(Connection connection) throws SQLException; }

    private <T> T inTransaction(Work<T> work) {
        try (Connection connection = connections.get()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("The change could not be saved. Nothing was changed.", ex);
        }
    }

    private static int update(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) statement.setObject(i + 1, parameters[i]);
            return statement.executeUpdate();
        }
    }

    private static int count(Connection connection, String sql, int userId, int parameters)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 1; i <= parameters; i++) statement.setInt(i, userId);
            try (ResultSet r = statement.executeQuery()) {
                return r.next() ? r.getInt(1) : 0;
            }
        }
    }

    private static BigDecimal escrowAmount(Connection connection, int gigId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(ESCROW_AMOUNT)) {
            statement.setInt(1, gigId);
            try (ResultSet r = statement.executeQuery()) {
                if (!r.next()) throw new IllegalStateException("Escrow not found");
                return r.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
            }
        }
    }
}
