package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.ProfilePhotoRepository;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class ProfilePhotoDAO implements ProfilePhotoRepository {
    private static final String UPDATE = """
            UPDATE PROFILE_PHOTOS SET content_type = ?, image_data = ?, updated_at = ? WHERE user_id = ?
            """;
    private static final String INSERT = """
            INSERT INTO PROFILE_PHOTOS (user_id, content_type, image_data, updated_at) VALUES (?, ?, ?, ?)
            """;
    private static final String FIND =
            "SELECT content_type, image_data, updated_at FROM PROFILE_PHOTOS WHERE user_id = ?";
    private static final String DELETE = "DELETE FROM PROFILE_PHOTOS WHERE user_id = ?";
    private static final String VERSIONS = "SELECT user_id, updated_at FROM PROFILE_PHOTOS";

    private final Supplier<Connection> connections;

    public ProfilePhotoDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public ProfilePhotoDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public void save(int userId, String contentType, byte[] data) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC));
        try (Connection connection = connections.get()) {
            try (PreparedStatement update = connection.prepareStatement(UPDATE)) {
                update.setString(1, contentType);
                update.setBytes(2, data);
                update.setTimestamp(3, now);
                update.setInt(4, userId);
                if (update.executeUpdate() == 1) return;
            }
            try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                insert.setInt(1, userId);
                insert.setString(2, contentType);
                insert.setBytes(3, data);
                insert.setTimestamp(4, now);
                insert.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to save the photo", ex);
        }
    }

    @Override
    public Optional<Photo> find(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FIND)) {
            statement.setInt(1, userId);
            try (ResultSet r = statement.executeQuery()) {
                if (!r.next()) return Optional.empty();
                return Optional.of(new Photo(r.getString("content_type"), r.getBytes("image_data"),
                        r.getTimestamp("updated_at").toLocalDateTime()));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load the photo", ex);
        }
    }

    @Override
    public boolean delete(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(DELETE)) {
            statement.setInt(1, userId);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to remove the photo", ex);
        }
    }

    @Override
    public Map<Integer, Long> versions() {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(VERSIONS);
             ResultSet r = statement.executeQuery()) {
            Map<Integer, Long> versions = new HashMap<>();
            while (r.next()) {
                versions.put(r.getInt("user_id"),
                        r.getTimestamp("updated_at").toLocalDateTime().toInstant(ZoneOffset.UTC).toEpochMilli());
            }
            return versions;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load photos", ex);
        }
    }
}
