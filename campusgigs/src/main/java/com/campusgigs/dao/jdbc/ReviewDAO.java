package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.ReviewRepository;
import com.campusgigs.model.Review;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class ReviewDAO implements ReviewRepository {
    private static final String EXISTS = "SELECT COUNT(*) FROM REVIEWS WHERE gig_id = ?";
    private static final String INSERT = """
            INSERT INTO REVIEWS (gig_id, client_id, freelancer_id, rating, comment)
            VALUES (?, ?, ?, ?, ?)
            """;
    private static final String REFRESH_AVERAGE = """
            UPDATE FREELANCER_PROFILES
            SET avg_rating = (SELECT CAST(AVG(CAST(r.rating AS DECIMAL(5,2))) AS DECIMAL(3,2))
                              FROM REVIEWS r WHERE r.freelancer_id = ?)
            WHERE freelancer_id = ?
            """;
    private static final String FIND_BY_FREELANCER = """
            SELECT r.review_id, r.gig_id, g.title, r.client_id, u.full_name, r.freelancer_id,
                   r.rating, r.comment, r.created_at
            FROM REVIEWS r
            JOIN GIGS g ON g.gig_id = r.gig_id
            JOIN USERS u ON u.user_id = r.client_id
            WHERE r.freelancer_id = ?
            ORDER BY r.created_at DESC, r.review_id DESC
            """;
    private static final String REVIEWED_GIGS = "SELECT gig_id FROM REVIEWS WHERE client_id = ?";

    private final Supplier<Connection> connections;

    public ReviewDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public ReviewDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public void create(int gigId, int clientId, int freelancerId, int rating, String comment) {
        try (Connection connection = connections.get()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement exists = connection.prepareStatement(EXISTS)) {
                    exists.setInt(1, gigId);
                    try (ResultSet result = exists.executeQuery()) {
                        if (result.next() && result.getInt(1) > 0) {
                            connection.rollback();
                            throw new IllegalStateException("This gig has already been reviewed");
                        }
                    }
                }
                try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                    insert.setInt(1, gigId);
                    insert.setInt(2, clientId);
                    insert.setInt(3, freelancerId);
                    insert.setInt(4, rating);
                    insert.setString(5, comment);
                    insert.executeUpdate();
                }
                try (PreparedStatement refresh = connection.prepareStatement(REFRESH_AVERAGE)) {
                    refresh.setInt(1, freelancerId);
                    refresh.setInt(2, freelancerId);
                    refresh.executeUpdate();
                }
                connection.commit();
            } catch (SQLException ex) {
                rollback(connection, ex);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to save review", ex);
        }
    }

    @Override
    public List<Review> findByFreelancer(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_FREELANCER)) {
            statement.setInt(1, freelancerId);
            List<Review> reviews = new ArrayList<>();
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    reviews.add(new Review(results.getInt("review_id"), results.getInt("gig_id"),
                            results.getString("title"), results.getInt("client_id"),
                            results.getString("full_name"), results.getInt("freelancer_id"),
                            results.getInt("rating"), results.getString("comment"),
                            results.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return reviews;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load reviews", ex);
        }
    }

    @Override
    public List<Integer> findReviewedGigIds(int clientId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(REVIEWED_GIGS)) {
            statement.setInt(1, clientId);
            List<Integer> ids = new ArrayList<>();
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) ids.add(results.getInt(1));
            }
            return ids;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load reviews", ex);
        }
    }

    private static void rollback(Connection connection, SQLException cause) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }
}
