package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.ResumeRepository;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class ResumeDAO implements ResumeRepository {
    private static final String UPDATE = """
            UPDATE FREELANCER_RESUMES SET file_name = ?, file_size = ?, file_data = ?, uploaded_at = ?
            WHERE freelancer_id = ?
            """;
    private static final String INSERT = """
            INSERT INTO FREELANCER_RESUMES (freelancer_id, file_name, file_size, file_data, uploaded_at)
            VALUES (?, ?, ?, ?, ?)
            """;
    private static final String INFO =
            "SELECT file_name, file_size, uploaded_at FROM FREELANCER_RESUMES WHERE freelancer_id = ?";
    private static final String FIND =
            "SELECT file_name, file_data, uploaded_at FROM FREELANCER_RESUMES WHERE freelancer_id = ?";
    private static final String DELETE = "DELETE FROM FREELANCER_RESUMES WHERE freelancer_id = ?";

    private final Supplier<Connection> connections;

    public ResumeDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public ResumeDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public void save(int freelancerId, String fileName, byte[] data) {
        Timestamp now = Timestamp.valueOf(LocalDateTime.now());
        try (Connection connection = connections.get()) {
            try (PreparedStatement update = connection.prepareStatement(UPDATE)) {
                update.setString(1, fileName);
                update.setInt(2, data.length);
                update.setBytes(3, data);
                update.setTimestamp(4, now);
                update.setInt(5, freelancerId);
                if (update.executeUpdate() == 1) return;
            }
            try (PreparedStatement insert = connection.prepareStatement(INSERT)) {
                insert.setInt(1, freelancerId);
                insert.setString(2, fileName);
                insert.setInt(3, data.length);
                insert.setBytes(4, data);
                insert.setTimestamp(5, now);
                insert.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to save the resume", ex);
        }
    }

    @Override
    public Optional<Info> info(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(INFO)) {
            statement.setInt(1, freelancerId);
            try (ResultSet r = statement.executeQuery()) {
                if (!r.next()) return Optional.empty();
                return Optional.of(new Info(r.getString("file_name"), r.getInt("file_size"),
                        r.getTimestamp("uploaded_at").toLocalDateTime()));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load the resume", ex);
        }
    }

    @Override
    public Optional<Resume> find(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(FIND)) {
            statement.setInt(1, freelancerId);
            try (ResultSet r = statement.executeQuery()) {
                if (!r.next()) return Optional.empty();
                return Optional.of(new Resume(r.getString("file_name"), r.getBytes("file_data"),
                        r.getTimestamp("uploaded_at").toLocalDateTime()));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load the resume", ex);
        }
    }

    @Override
    public boolean delete(int freelancerId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(DELETE)) {
            statement.setInt(1, freelancerId);
            return statement.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to remove the resume", ex);
        }
    }
}
