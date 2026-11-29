package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.HireRequestRepository;
import com.campusgigs.model.HireRequest;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class HireRequestDAO implements HireRequestRepository {
    private static final String PENDING_EXISTS = """
            SELECT COUNT(*) FROM HIRE_REQUESTS
            WHERE gig_id = ? AND freelancer_id = ? AND status = 'PENDING'
            """;
    private static final String INSERT = """
            INSERT INTO HIRE_REQUESTS (gig_id, client_id, freelancer_id, status)
            VALUES (?, ?, ?, 'PENDING')
            """;
    private static final String SELECT = """
            SELECT h.request_id, h.gig_id, g.title, g.description, g.budget_tokens, g.deadline,
                   h.client_id, u.full_name, h.freelancer_id, h.status, h.created_at
            FROM HIRE_REQUESTS h
            JOIN GIGS g ON g.gig_id = h.gig_id
            JOIN USERS u ON u.user_id = h.client_id
            """;
    private static final String BY_ID = SELECT + " WHERE h.request_id = ?";
    private static final String PENDING_FOR_FREELANCER = SELECT
            + " WHERE h.freelancer_id = ? AND h.status = 'PENDING' AND g.status = 'OPEN'"
            + " ORDER BY h.created_at DESC, h.request_id DESC";
    private static final String RESOLVE = """
            UPDATE HIRE_REQUESTS SET status = ? WHERE request_id = ? AND status = 'PENDING'
            """;
    private static final String CLOSE_OTHERS = """
            UPDATE HIRE_REQUESTS SET status = 'CLOSED'
            WHERE gig_id = ? AND request_id <> ? AND status = 'PENDING'
            """;

    private final Supplier<Connection> connections;

    public HireRequestDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public HireRequestDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public int create(int gigId, int clientId, int freelancerId) {
        try (Connection connection = connections.get()) {
            try (PreparedStatement exists = connection.prepareStatement(PENDING_EXISTS)) {
                exists.setInt(1, gigId);
                exists.setInt(2, freelancerId);
                try (ResultSet result = exists.executeQuery()) {
                    if (result.next() && result.getInt(1) > 0) {
                        throw new IllegalStateException(
                                "You already sent this freelancer a request for this gig");
                    }
                }
            }
            try (PreparedStatement insert = connection.prepareStatement(INSERT,
                    Statement.RETURN_GENERATED_KEYS)) {
                insert.setInt(1, gigId);
                insert.setInt(2, clientId);
                insert.setInt(3, freelancerId);
                insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    if (!keys.next()) throw new SQLException("No request id was generated");
                    return keys.getInt(1);
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to send hire request", ex);
        }
    }

    @Override
    public Optional<HireRequest> findById(int requestId) {
        List<HireRequest> found = query(BY_ID, requestId);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public List<HireRequest> findPendingForFreelancer(int freelancerId) {
        return query(PENDING_FOR_FREELANCER, freelancerId);
    }

    @Override
    public boolean resolve(int requestId, String status) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(RESOLVE)) {
            statement.setString(1, status);
            statement.setInt(2, requestId);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update hire request", ex);
        }
    }

    @Override
    public void closeOthers(int gigId, int keepRequestId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(CLOSE_OTHERS)) {
            statement.setInt(1, gigId);
            statement.setInt(2, keepRequestId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update hire requests", ex);
        }
    }

    private List<HireRequest> query(String sql, int id) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            List<HireRequest> requests = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) {
                    requests.add(new HireRequest(r.getInt("request_id"), r.getInt("gig_id"),
                            r.getString("title"), r.getString("description"),
                            r.getBigDecimal("budget_tokens"),
                            r.getTimestamp("deadline").toLocalDateTime(), r.getInt("client_id"),
                            r.getString("full_name"), r.getInt("freelancer_id"),
                            r.getString("status"), r.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return requests;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load hire requests", ex);
        }
    }
}
