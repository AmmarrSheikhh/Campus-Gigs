package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.GigActivityRepository;
import com.campusgigs.model.GigActivity;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class GigActivityDAO implements GigActivityRepository {
    private static final String FIND_BY_USER = """
            SELECT gig_id, title, status, created_at
            FROM GIGS
            WHERE client_id = ? OR assigned_freelancer_id = ?
            ORDER BY created_at DESC, gig_id DESC
            """;

    private final Supplier<Connection> connections;

    public GigActivityDAO(Supplier<Connection> connections) {
        this.connections = connections;
    }

    @Override
    public List<GigActivity> findByUser(int userId) {
        List<GigActivity> activities = new ArrayList<>();
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FIND_BY_USER)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    activities.add(new GigActivity(results.getInt("gig_id"),
                            results.getString("title"), results.getString("status"),
                            results.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return activities;
        } catch (SQLException ex) {
            throw new RuntimeException("Unable to load gig activity", ex);
        }
    }
}
