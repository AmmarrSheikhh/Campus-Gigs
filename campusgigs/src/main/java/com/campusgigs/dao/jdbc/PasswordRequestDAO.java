package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.PasswordRequestRepository;
import com.campusgigs.model.PasswordChangeRequest;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class PasswordRequestDAO implements PasswordRequestRepository {
    private static final String REPLACE_PENDING = """
            UPDATE PASSWORD_CHANGE_REQUESTS SET status = 'REPLACED', decided_at = ?
            WHERE user_id = ? AND status = 'PENDING'
            """;
    private static final String INSERT = """
            INSERT INTO PASSWORD_CHANGE_REQUESTS (user_id, password_hash, note, status, created_at)
            VALUES (?, ?, ?, 'PENDING', ?)
            """;
    private static final String SELECT = """
            SELECT r.request_id, r.user_id, u.full_name, u.email, u.role, r.note, r.status, r.created_at
            FROM PASSWORD_CHANGE_REQUESTS r
            JOIN USERS u ON u.user_id = r.user_id
            """;
    private static final String PENDING = SELECT
            + " WHERE r.status = 'PENDING' AND r.created_at >= ? AND u.account_status <> 'DELETED'"
            + " ORDER BY r.created_at ASC, r.request_id ASC";
    private static final String BY_ID = SELECT + " WHERE r.request_id = ?";
    private static final String LOCK = """
            SELECT user_id, password_hash, status, created_at FROM PASSWORD_CHANGE_REQUESTS
            WHERE request_id = ? FOR UPDATE
            """;
    private static final String SET_PASSWORD = """
            UPDATE USERS SET password_hash = ? WHERE user_id = ? AND account_status <> 'DELETED'
            """;
    private static final String CLEAR_RESET_LINKS = "DELETE FROM PASSWORD_RESET_TOKENS WHERE user_id = ?";
    private static final String DECIDE = """
            UPDATE PASSWORD_CHANGE_REQUESTS SET status = ?, admin_id = ?, admin_note = ?, decided_at = ?
            WHERE request_id = ? AND status = 'PENDING'
            """;

    private final Supplier<Connection> connections;

    public PasswordRequestDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public PasswordRequestDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public int create(int userId, String passwordHash, String note) {
        return inTransaction(connection -> {
            Timestamp now = Timestamp.valueOf(LocalDateTime.now());
            try (PreparedStatement replace = connection.prepareStatement(REPLACE_PENDING)) {
                replace.setTimestamp(1, now);
                replace.setInt(2, userId);
                replace.executeUpdate();
            }
            try (PreparedStatement insert = connection.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
                insert.setInt(1, userId);
                insert.setString(2, passwordHash);
                insert.setString(3, note);
                insert.setTimestamp(4, now);
                insert.executeUpdate();
                try (ResultSet keys = insert.getGeneratedKeys()) {
                    if (!keys.next()) throw new IllegalStateException("Request id was not generated");
                    return keys.getInt(1);
                }
            }
        });
    }

    @Override
    public List<PasswordChangeRequest> pending(LocalDateTime notBefore) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(PENDING)) {
            statement.setTimestamp(1, Timestamp.valueOf(notBefore));
            return read(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load password requests", ex);
        }
    }

    @Override
    public Optional<PasswordChangeRequest> find(int requestId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(BY_ID)) {
            statement.setInt(1, requestId);
            List<PasswordChangeRequest> found = read(statement);
            return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load the password request", ex);
        }
    }

    @Override
    public PasswordChangeRequest approve(int requestId, int adminId, LocalDateTime notBefore) {
        return inTransaction(connection -> {
            int userId;
            String hash;
            try (PreparedStatement lock = connection.prepareStatement(LOCK)) {
                lock.setInt(1, requestId);
                try (ResultSet r = lock.executeQuery()) {
                    if (!r.next()) throw new NoSuchElementException("Password request not found");
                    if (!"PENDING".equals(r.getString("status"))) {
                        throw new IllegalStateException("This request was already handled");
                    }
                    if (r.getTimestamp("created_at").toLocalDateTime().isBefore(notBefore)) {
                        throw new IllegalStateException("This request has expired. Ask the user to send a new one.");
                    }
                    userId = r.getInt("user_id");
                    hash = r.getString("password_hash");
                }
            }
            try (PreparedStatement set = connection.prepareStatement(SET_PASSWORD)) {
                set.setString(1, hash);
                set.setInt(2, userId);
                if (set.executeUpdate() != 1) throw new IllegalStateException("This account no longer exists");
            }
            try (PreparedStatement clear = connection.prepareStatement(CLEAR_RESET_LINKS)) {
                clear.setInt(1, userId);
                clear.executeUpdate();
            }
            decide(connection, requestId, "APPROVED", adminId, null);
            return byId(connection, requestId);
        });
    }

    @Override
    public PasswordChangeRequest reject(int requestId, int adminId, String adminNote) {
        return inTransaction(connection -> {
            if (decide(connection, requestId, "REJECTED", adminId, adminNote) != 1) {
                if (byIdOrNull(connection, requestId) == null) throw new NoSuchElementException("Password request not found");
                throw new IllegalStateException("This request was already handled");
            }
            return byId(connection, requestId);
        });
    }

    private static int decide(Connection connection, int requestId, String status, int adminId, String note)
            throws SQLException {
        try (PreparedStatement update = connection.prepareStatement(DECIDE)) {
            update.setString(1, status);
            update.setInt(2, adminId);
            update.setString(3, note);
            update.setTimestamp(4, Timestamp.valueOf(LocalDateTime.now()));
            update.setInt(5, requestId);
            return update.executeUpdate();
        }
    }

    private static PasswordChangeRequest byId(Connection connection, int requestId) throws SQLException {
        PasswordChangeRequest request = byIdOrNull(connection, requestId);
        if (request == null) throw new NoSuchElementException("Password request not found");
        return request;
    }

    private static PasswordChangeRequest byIdOrNull(Connection connection, int requestId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(BY_ID)) {
            statement.setInt(1, requestId);
            List<PasswordChangeRequest> found = read(statement);
            return found.isEmpty() ? null : found.get(0);
        }
    }

    private static List<PasswordChangeRequest> read(PreparedStatement statement) throws SQLException {
        List<PasswordChangeRequest> requests = new ArrayList<>();
        try (ResultSet r = statement.executeQuery()) {
            while (r.next()) {
                requests.add(new PasswordChangeRequest(r.getInt("request_id"), r.getInt("user_id"),
                        r.getString("full_name"), r.getString("email"), r.getString("role"), r.getString("note"),
                        r.getString("status"), r.getTimestamp("created_at").toLocalDateTime()));
            }
        }
        return requests;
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
            throw new IllegalStateException("The password request could not be saved. Nothing was changed.", ex);
        }
    }
}
