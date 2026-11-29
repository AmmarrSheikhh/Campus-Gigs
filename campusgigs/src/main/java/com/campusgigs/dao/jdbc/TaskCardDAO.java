package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.TaskCardRepository;
import com.campusgigs.model.TaskCard;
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

public final class TaskCardDAO implements TaskCardRepository {
    private static final String SELECT = """
            SELECT c.card_id, c.gig_id, c.title, c.status, c.created_by, u.full_name, c.created_at
            FROM TASK_CARDS c
            JOIN USERS u ON u.user_id = c.created_by
            """;
    private static final String BY_GIG = SELECT + " WHERE c.gig_id = ? ORDER BY c.created_at, c.card_id";
    private static final String BY_ID = SELECT + " WHERE c.card_id = ?";
    private static final String INSERT = """
            INSERT INTO TASK_CARDS (gig_id, title, status, created_by) VALUES (?, ?, 'TODO', ?)
            """;
    private static final String MOVE = """
            UPDATE TASK_CARDS SET status = ? WHERE card_id = ? AND gig_id = ?
            """;
    private static final String DELETE = """
            DELETE FROM TASK_CARDS WHERE card_id = ? AND gig_id = ? AND created_by = ?
            """;

    private final Supplier<Connection> connections;

    public TaskCardDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public TaskCardDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public List<TaskCard> findByGig(int gigId) {
        return query(BY_GIG, gigId);
    }

    @Override
    public Optional<TaskCard> findById(int cardId) {
        List<TaskCard> found = query(BY_ID, cardId);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public int create(int gigId, String title, int createdBy) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(INSERT,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, gigId);
            statement.setString(2, title);
            statement.setInt(3, createdBy);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("No card id was generated");
                return keys.getInt(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to add card", ex);
        }
    }

    @Override
    public boolean move(int cardId, int gigId, String status) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(MOVE)) {
            statement.setString(1, status);
            statement.setInt(2, cardId);
            statement.setInt(3, gigId);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to move card", ex);
        }
    }

    @Override
    public boolean delete(int cardId, int gigId, int createdBy) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(DELETE)) {
            statement.setInt(1, cardId);
            statement.setInt(2, gigId);
            statement.setInt(3, createdBy);
            return statement.executeUpdate() == 1;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to remove card", ex);
        }
    }

    private List<TaskCard> query(String sql, int id) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            List<TaskCard> cards = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) {
                    cards.add(new TaskCard(r.getInt("card_id"), r.getInt("gig_id"),
                            r.getString("title"), r.getString("status"), r.getInt("created_by"),
                            r.getString("full_name"), r.getTimestamp("created_at").toLocalDateTime()));
                }
            }
            return cards;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load board", ex);
        }
    }
}
