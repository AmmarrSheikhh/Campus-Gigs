package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.ClientReviewRepository;
import com.campusgigs.model.ClientRating;
import com.campusgigs.model.ClientReview;
import com.campusgigs.util.JDBCConnectionManager;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class ClientReviewDAO implements ClientReviewRepository {
    private static final String EXISTS = "SELECT COUNT(*) FROM CLIENT_REVIEWS WHERE gig_id = ?";
    private static final String INSERT = """
            INSERT INTO CLIENT_REVIEWS (gig_id, client_id, freelancer_id, rating, comment)
            VALUES (?, ?, ?, ?, ?)
            """;
    private static final String REVIEWED_GIGS =
            "SELECT gig_id FROM CLIENT_REVIEWS WHERE freelancer_id = ?";
    private static final String FIND_BY_CLIENT = """
            SELECT r.review_id, r.gig_id, g.title, r.client_id, r.freelancer_id,
                   r.rating, r.comment, r.created_at
            FROM CLIENT_REVIEWS r
            JOIN GIGS g ON g.gig_id = r.gig_id
            WHERE r.client_id = ?
            ORDER BY r.created_at DESC, r.review_id DESC
            """;
    private static final String RATINGS = """
            SELECT client_id, AVG(CAST(rating AS DECIMAL(5,2))) AS avg_rating, COUNT(*) AS review_count
            FROM CLIENT_REVIEWS
            GROUP BY client_id
            """;

    private final Supplier<Connection> connections;

    public ClientReviewDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public ClientReviewDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public void create(int gigId, int clientId, int freelancerId, int rating, String comment) {
        try (Connection connection = connections.get()) {
            try (PreparedStatement exists = connection.prepareStatement(EXISTS)) {
                exists.setInt(1, gigId);
                try (ResultSet result = exists.executeQuery()) {
                    if (result.next() && result.getInt(1) > 0) {
                        throw new IllegalStateException("You have already rated the client for this gig");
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
        } catch (SQLException ex) {
            // The UNIQUE(gig_id) constraint catches a concurrent duplicate.
            throw new IllegalStateException("Unable to save the client review", ex);
        }
    }

    @Override
    public List<Integer> findReviewedGigIds(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(REVIEWED_GIGS)) {
            statement.setInt(1, freelancerId);
            List<Integer> ids = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) ids.add(r.getInt(1));
            }
            return ids;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load client reviews", ex);
        }
    }

    @Override
    public List<ClientReview> findByClient(int clientId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_CLIENT)) {
            statement.setInt(1, clientId);
            List<ClientReview> reviews = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) {
                    reviews.add(new ClientReview(r.getInt("review_id"), r.getInt("gig_id"),
                            r.getString("title"), r.getInt("client_id"), r.getInt("freelancer_id"),
                            r.getInt("rating"), r.getString("comment"),
                            r.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return reviews;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load client reviews", ex);
        }
    }

    @Override
    public List<ClientRating> ratings() {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(RATINGS)) {
            List<ClientRating> ratings = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) {
                    ratings.add(new ClientRating(r.getInt("client_id"),
                            r.getBigDecimal("avg_rating").setScale(1, RoundingMode.HALF_UP),
                            r.getInt("review_count")));
                }
            }
            return ratings;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load client ratings", ex);
        }
    }
}
