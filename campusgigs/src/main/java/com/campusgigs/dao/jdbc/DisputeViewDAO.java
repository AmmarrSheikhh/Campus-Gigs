package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.DisputeViewRepository;
import com.campusgigs.model.DisputeView;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class DisputeViewDAO implements DisputeViewRepository {
    private static final String SELECT = """
            SELECT d.dispute_id, d.gig_id, g.title, g.client_id, g.assigned_freelancer_id,
                   d.raised_by_user_id, u.full_name, d.reason, d.status, d.resolution_notes,
                   d.created_at, d.resolved_at
            FROM DISPUTES d
            JOIN GIGS g ON g.gig_id = d.gig_id
            JOIN USERS u ON u.user_id = d.raised_by_user_id
            """;
    private static final String FOR_USER = SELECT
            + " WHERE g.client_id = ? OR g.assigned_freelancer_id = ?"
            + " ORDER BY d.created_at DESC, d.dispute_id DESC";
    private static final String BY_ID = SELECT + " WHERE d.dispute_id = ?";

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

    private static List<DisputeView> read(PreparedStatement statement) throws SQLException {
        List<DisputeView> disputes = new ArrayList<>();
        try (ResultSet r = statement.executeQuery()) {
            while (r.next()) {
                int freelancer = r.getInt("assigned_freelancer_id");
                Integer freelancerId = r.wasNull() ? null : freelancer;
                Timestamp resolved = r.getTimestamp("resolved_at");
                disputes.add(new DisputeView(r.getInt("dispute_id"), r.getInt("gig_id"),
                        r.getString("title"), r.getInt("client_id"), freelancerId,
                        r.getInt("raised_by_user_id"), r.getString("full_name"),
                        r.getString("reason"), r.getString("status"),
                        r.getString("resolution_notes"),
                        r.getTimestamp("created_at").toLocalDateTime(),
                        resolved == null ? null : resolved.toLocalDateTime()));
            }
        }
        return disputes;
    }
}
