package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.PasswordResetTokenRepository;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;

public final class PasswordResetTokenDAO implements PasswordResetTokenRepository {
    private final Supplier<Connection> connections;

    public PasswordResetTokenDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public PasswordResetTokenDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public void replaceForUser(int userId, String tokenHash, Instant expiresAt) {
        try (Connection connection = connections.get()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM PASSWORD_RESET_TOKENS WHERE user_id = ?")) {
                    delete.setInt(1, userId);
                    delete.executeUpdate();
                }
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO PASSWORD_RESET_TOKENS (user_id, token_hash, expires_at) "
                                + "VALUES (?, ?, ?)")) {
                    insert.setInt(1, userId);
                    insert.setString(2, tokenHash);
                    insert.setTimestamp(3, Timestamp.from(expiresAt));
                    insert.executeUpdate();
                }
                connection.commit();
            } catch (SQLException ex) {
                rollback(connection, ex);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to store password reset token", ex);
        }
    }

    @Override
    public boolean consume(String tokenHash, Instant now, String newPasswordHash) {
        try (Connection connection = connections.get()) {
            connection.setAutoCommit(false);
            try {
                int userId;
                try (PreparedStatement find = connection.prepareStatement(
                        "SELECT user_id FROM PASSWORD_RESET_TOKENS "
                                + "WHERE token_hash = ? AND expires_at > ?")) {
                    find.setString(1, tokenHash);
                    find.setTimestamp(2, Timestamp.from(now));
                    try (ResultSet result = find.executeQuery()) {
                        if (!result.next()) {
                            connection.rollback();
                            return false;
                        }
                        userId = result.getInt("user_id");
                    }
                }

                try (PreparedStatement delete = connection.prepareStatement(
                        "DELETE FROM PASSWORD_RESET_TOKENS "
                                + "WHERE token_hash = ? AND expires_at > ?")) {
                    delete.setString(1, tokenHash);
                    delete.setTimestamp(2, Timestamp.from(now));
                    if (delete.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }

                try (PreparedStatement update = connection.prepareStatement(
                        "UPDATE USERS SET password_hash = ? "
                                + "WHERE user_id = ? AND account_status = 'ACTIVE'")) {
                    update.setString(1, newPasswordHash);
                    update.setInt(2, userId);
                    if (update.executeUpdate() != 1) {
                        connection.rollback();
                        return false;
                    }
                }

                connection.commit();
                return true;
            } catch (SQLException ex) {
                rollback(connection, ex);
                throw ex;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to reset account password", ex);
        }
    }

    private void rollback(Connection connection, SQLException cause) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            cause.addSuppressed(rollbackError);
        }
    }
}
