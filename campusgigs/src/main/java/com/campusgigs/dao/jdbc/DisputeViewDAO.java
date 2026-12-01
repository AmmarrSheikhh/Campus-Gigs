package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.DisputeViewRepository;
import com.campusgigs.model.AdminDisputeView;
import com.campusgigs.model.DisputeView;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class DisputeViewDAO implements DisputeViewRepository {
    private static final String SELECT = """
            SELECT d.dispute_id, d.gig_id, g.title, g.client_id, g.assigned_freelancer_id,
                   d.raised_by_user_id, u.full_name, d.reason, d.status, d.resolution_notes,
                   d.created_at, d.resolved_at, d.resolution_type, d.freelancer_amount, d.client_amount
            FROM DISPUTES d
            JOIN GIGS g ON g.gig_id = d.gig_id
            JOIN USERS u ON u.user_id = d.raised_by_user_id
            """;
    private static final String FOR_USER = SELECT
            + " WHERE g.client_id = ? OR g.assigned_freelancer_id = ?"
            + " ORDER BY d.created_at DESC, d.dispute_id DESC";
    private static final String BY_ID = SELECT + " WHERE d.dispute_id = ?";

    private static final String ADMIN_SELECT = """
            SELECT d.dispute_id, d.gig_id, g.title, g.description, g.budget_tokens, g.deadline,
                   g.created_at AS gig_created_at, g.status AS gig_status, g.submission_notes,
                   g.client_id, c.full_name AS client_name, c.email AS client_email,
                   g.assigned_freelancer_id, f.full_name AS freelancer_name, f.email AS freelancer_email,
                   d.raised_by_user_id, r.full_name AS raised_by_name,
                   d.reason, d.status, d.created_at, d.resolved_at, d.resolution_type,
                   d.freelancer_amount, d.client_amount, d.resolution_notes,
                   a.full_name AS admin_name, e.amount_tokens AS escrow_amount,
                   (SELECT COUNT(*) FROM TASK_CARDS t WHERE t.gig_id = d.gig_id AND t.status = 'DONE') AS tasks_done,
                   (SELECT COUNT(*) FROM TASK_CARDS t WHERE t.gig_id = d.gig_id) AS tasks_total
            FROM DISPUTES d
            JOIN GIGS g ON g.gig_id = d.gig_id
            JOIN USERS c ON c.user_id = g.client_id
            LEFT JOIN USERS f ON f.user_id = g.assigned_freelancer_id
            JOIN USERS r ON r.user_id = d.raised_by_user_id
            LEFT JOIN USERS a ON a.user_id = d.resolved_by_admin_id
            LEFT JOIN ESCROW_TRANSACTIONS e ON e.gig_id = d.gig_id
            """;
    private static final String ADMIN_OPEN = ADMIN_SELECT
            + " WHERE d.status = 'OPEN' ORDER BY d.created_at ASC, d.dispute_id ASC";
    private static final String ADMIN_RESOLVED = ADMIN_SELECT
            + " WHERE d.status = 'RESOLVED' ORDER BY d.resolved_at DESC, d.dispute_id DESC";
    private static final String ADMIN_BY_ID = ADMIN_SELECT + " WHERE d.dispute_id = ?";

    private final Supplier<Connection> connections;

    public DisputeViewDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public DisputeViewDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public List<DisputeView> findForUser(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FOR_USER)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            return read(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load disputes", ex);
        }
    }

    @Override
    public Optional<DisputeView> findById(int disputeId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(BY_ID)) {
            statement.setInt(1, disputeId);
            List<DisputeView> found = read(statement);
            return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load dispute", ex);
        }
    }

    @Override
    public List<AdminDisputeView> findForAdmin(String status) {
        String sql = "RESOLVED".equals(status) ? ADMIN_RESOLVED : ADMIN_OPEN;
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            return readAdmin(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load disputes", ex);
        }
    }

    @Override
    public Optional<AdminDisputeView> findAdminById(int disputeId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(ADMIN_BY_ID)) {
            statement.setInt(1, disputeId);
            List<AdminDisputeView> found = readAdmin(statement);
            return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load dispute", ex);
        }
    }

    private static List<DisputeView> read(PreparedStatement statement) throws SQLException {
        List<DisputeView> disputes = new ArrayList<>();
        try (ResultSet r = statement.executeQuery()) {
            while (r.next()) {
                disputes.add(new DisputeView(r.getInt("dispute_id"), r.getInt("gig_id"),
                        r.getString("title"), r.getInt("client_id"), nullableInt(r, "assigned_freelancer_id"),
                        r.getInt("raised_by_user_id"), r.getString("full_name"),
                        r.getString("reason"), r.getString("status"),
                        r.getString("resolution_notes"), time(r, "created_at"), time(r, "resolved_at"),
                        r.getString("resolution_type"), r.getBigDecimal("freelancer_amount"),
                        r.getBigDecimal("client_amount")));
            }
        }
        return disputes;
    }

    private static List<AdminDisputeView> readAdmin(PreparedStatement statement) throws SQLException {
        List<AdminDisputeView> disputes = new ArrayList<>();
        try (ResultSet r = statement.executeQuery()) {
            while (r.next()) {
                int clientId = r.getInt("client_id");
                Integer freelancerId = nullableInt(r, "assigned_freelancer_id");
                int raisedBy = r.getInt("raised_by_user_id");
                String raisedByRole = raisedBy == clientId ? "CLIENT"
                        : freelancerId != null && raisedBy == freelancerId ? "FREELANCER" : "ADMIN";
                String notes = r.getString("submission_notes");
                var amount = r.getBigDecimal("escrow_amount");
                disputes.add(new AdminDisputeView(r.getInt("dispute_id"), r.getInt("gig_id"),
                        r.getString("title"), r.getString("description"),
                        amount != null ? amount : r.getBigDecimal("budget_tokens"),
                        time(r, "deadline"), time(r, "gig_created_at"), r.getString("gig_status"),
                        notes != null && !notes.isBlank(), notes,
                        r.getInt("tasks_done"), r.getInt("tasks_total"),
                        clientId, r.getString("client_name"), r.getString("client_email"),
                        freelancerId, r.getString("freelancer_name"), r.getString("freelancer_email"),
                        raisedBy, r.getString("raised_by_name"), raisedByRole,
                        r.getString("reason"), r.getString("status"), time(r, "created_at"),
                        time(r, "resolved_at"), r.getString("resolution_type"),
                        r.getBigDecimal("freelancer_amount"), r.getBigDecimal("client_amount"),
                        r.getString("resolution_notes"), r.getString("admin_name"),
                        AdminDisputeView.allowedFor(raisedByRole)));
            }
        }
        return disputes;
    }

    private static Integer nullableInt(ResultSet r, String column) throws SQLException {
        int value = r.getInt(column);
        return r.wasNull() ? null : value;
    }

    private static LocalDateTime time(ResultSet r, String column) throws SQLException {
        Timestamp value = r.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
