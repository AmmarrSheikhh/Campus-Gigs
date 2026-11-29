package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.NotificationRepository;
import com.campusgigs.model.Notification;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class NotificationDAO implements NotificationRepository {
    private static final String INSERT = """
            INSERT INTO NOTIFICATIONS (user_id, type, message, gig_id) VALUES (?, ?, ?, ?)
            """;
    private static final String RECENT = """
            SELECT notification_id, user_id, type, message, gig_id, is_read, created_at
            FROM NOTIFICATIONS
            WHERE user_id = ?
            ORDER BY created_at DESC, notification_id DESC
            OFFSET 0 ROWS FETCH NEXT ? ROWS ONLY
            """;
    private static final String UNREAD = """
            SELECT COUNT(*) FROM NOTIFICATIONS WHERE user_id = ? AND is_read = 0
            """;
    private static final String MARK_READ = """
            UPDATE NOTIFICATIONS SET is_read = 1 WHERE user_id = ? AND is_read = 0
            """;

    private final Supplier<Connection> connections;

    public NotificationDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public NotificationDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public void create(int userId, String type, String message, Integer gigId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(INSERT)) {
            statement.setInt(1, userId);
            statement.setString(2, type);
            statement.setString(3, message.length() > 300 ? message.substring(0, 297) + "..." : message);
            if (gigId == null) statement.setNull(4, Types.INTEGER);
            else statement.setInt(4, gigId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to save notification", ex);
        }
    }

    @Override
    public List<Notification> findRecent(int userId, int limit) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(RECENT)) {
            statement.setInt(1, userId);
            statement.setInt(2, limit);
            List<Notification> items = new ArrayList<>();
            try (ResultSet results = statement.executeQuery()) {
                while (results.next()) {
                    int gig = results.getInt("gig_id");
                    Integer gigId = results.wasNull() ? null : gig;
                    items.add(new Notification(results.getInt("notification_id"),
                            results.getInt("user_id"), results.getString("type"),
                            results.getString("message"), gigId, results.getBoolean("is_read"),
                            results.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return items;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load notifications", ex);
        }
    }

    @Override
    public int countUnread(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(UNREAD)) {
            statement.setInt(1, userId);
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? results.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load notifications", ex);
        }
    }

    @Override
    public void markAllRead(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(MARK_READ)) {
            statement.setInt(1, userId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update notifications", ex);
        }
    }
}
