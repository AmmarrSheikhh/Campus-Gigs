package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.MessageRepository;
import com.campusgigs.model.ChatContact;
import com.campusgigs.model.ChatMessage;
import com.campusgigs.model.Conversation;
import com.campusgigs.util.JDBCConnectionManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public final class MessageDAO implements MessageRepository {
    private static final String INSERT = """
            INSERT INTO MESSAGES (sender_id, recipient_id, body, is_read, created_at)
            VALUES (?, ?, ?, FALSE, ?)
            """;
    private static final String THREAD = """
            SELECT message_id, sender_id, recipient_id, body, is_read, created_at
            FROM MESSAGES
            WHERE (sender_id = ? AND recipient_id = ?) OR (sender_id = ? AND recipient_id = ?)
            ORDER BY created_at DESC, message_id DESC
            LIMIT ?
            """;
    private static final String MARK_READ = """
            UPDATE MESSAGES SET is_read = TRUE
            WHERE recipient_id = ? AND sender_id = ? AND is_read = FALSE
            """;
    private static final String CONVERSATIONS = """
            SELECT m.message_id, m.sender_id, m.recipient_id, m.body, m.is_read, m.created_at,
                   u.user_id AS other_id, u.full_name AS other_name, u.role AS other_role,
                   u.account_status AS other_status
            FROM MESSAGES m
            JOIN USERS u ON u.user_id = CASE WHEN m.sender_id = ? THEN m.recipient_id ELSE m.sender_id END
            WHERE m.sender_id = ? OR m.recipient_id = ?
            ORDER BY m.created_at DESC, m.message_id DESC
            LIMIT 2000
            """;
    private static final String UNREAD = """
            SELECT COUNT(*) FROM MESSAGES WHERE recipient_id = ? AND is_read = FALSE
            """;
    private static final String WORK_CONTACTS = """
            SELECT u.user_id, u.full_name, u.role, u.account_status
            FROM USERS u
            WHERE u.account_status = 'ACTIVE' AND u.user_id <> ? AND (
                  u.role = 'ADMINISTRATOR'
               OR u.user_id IN (SELECT g.assigned_freelancer_id FROM GIGS g WHERE g.client_id = ?)
               OR u.user_id IN (SELECT a.freelancer_id FROM GIG_APPLICATIONS a
                                JOIN GIGS g ON g.gig_id = a.gig_id WHERE g.client_id = ?)
               OR u.user_id IN (SELECT g.client_id FROM GIGS g WHERE g.assigned_freelancer_id = ?)
               OR u.user_id IN (SELECT g.client_id FROM GIG_APPLICATIONS a
                                JOIN GIGS g ON g.gig_id = a.gig_id WHERE a.freelancer_id = ?)
               OR u.user_id IN (SELECT h.freelancer_id FROM HIRE_REQUESTS h WHERE h.client_id = ?)
               OR u.user_id IN (SELECT h.client_id FROM HIRE_REQUESTS h WHERE h.freelancer_id = ?))
            ORDER BY u.role, u.full_name
            """;
    private static final String ALL_CONTACTS = """
            SELECT u.user_id, u.full_name, u.role, u.account_status
            FROM USERS u
            WHERE u.account_status = 'ACTIVE' AND u.user_id <> ?
            ORDER BY u.role, u.full_name
            """;

    private final Supplier<Connection> connections;

    public MessageDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public MessageDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public ChatMessage send(int senderId, int recipientId, String body) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(INSERT,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, senderId);
            statement.setInt(2, recipientId);
            statement.setString(3, body);
            statement.setTimestamp(4, Timestamp.valueOf(now));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new IllegalStateException("Message id was not generated");
                return new ChatMessage(keys.getInt(1), senderId, recipientId, body, false,
                        now.toInstant(ZoneOffset.UTC));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to send message", ex);
        }
    }

    @Override
    public List<ChatMessage> thread(int userId, int otherId, int limit) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(THREAD)) {
            statement.setInt(1, userId);
            statement.setInt(2, otherId);
            statement.setInt(3, otherId);
            statement.setInt(4, userId);
            statement.setInt(5, limit);
            List<ChatMessage> messages = new ArrayList<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) messages.add(message(r));
            }
            Collections.reverse(messages);
            return messages;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load messages", ex);
        }
    }

    @Override
    public void markRead(int userId, int fromUserId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(MARK_READ)) {
            statement.setInt(1, userId);
            statement.setInt(2, fromUserId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update messages", ex);
        }
    }

    @Override
    public List<Conversation> conversations(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(CONVERSATIONS)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            statement.setInt(3, userId);
            Map<Integer, Conversation> byPartner = new LinkedHashMap<>();
            Map<Integer, Integer> unread = new LinkedHashMap<>();
            try (ResultSet r = statement.executeQuery()) {
                while (r.next()) {
                    ChatMessage m = message(r);
                    int other = r.getInt("other_id");
                    if (m.recipientId() == userId && !m.read()) unread.merge(other, 1, Integer::sum);
                    byPartner.putIfAbsent(other, new Conversation(other, r.getString("other_name"),
                            r.getString("other_role"), "ACTIVE".equals(r.getString("other_status")),
                            m.body(), m.senderId() == userId, m.createdAt(), 0));
                }
            }
            return byPartner.values().stream()
                    .map(c -> new Conversation(c.userId(), c.fullName(), c.role(), c.active(),
                            c.lastMessage(), c.lastFromMe(), c.lastAt(),
                            unread.getOrDefault(c.userId(), 0)))
                    .toList();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load conversations", ex);
        }
    }

    @Override
    public int countUnread(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(UNREAD)) {
            statement.setInt(1, userId);
            try (ResultSet r = statement.executeQuery()) {
                return r.next() ? r.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load messages", ex);
        }
    }

    @Override
    public List<ChatContact> workContacts(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(WORK_CONTACTS)) {
            for (int i = 1; i <= 7; i++) statement.setInt(i, userId);
            return contacts(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load contacts", ex);
        }
    }

    @Override
    public List<ChatContact> allContacts(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(ALL_CONTACTS)) {
            statement.setInt(1, userId);
            return contacts(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load contacts", ex);
        }
    }

    private static List<ChatContact> contacts(PreparedStatement statement) throws SQLException {
        List<ChatContact> contacts = new ArrayList<>();
        try (ResultSet r = statement.executeQuery()) {
            while (r.next()) {
                contacts.add(new ChatContact(r.getInt("user_id"), r.getString("full_name"),
                        r.getString("role"), "ACTIVE".equals(r.getString("account_status"))));
            }
        }
        return contacts;
    }

    private static ChatMessage message(ResultSet r) throws SQLException {
        return new ChatMessage(r.getInt("message_id"), r.getInt("sender_id"),
                r.getInt("recipient_id"), r.getString("body"), r.getBoolean("is_read"),
                toInstant(r.getTimestamp("created_at")));
    }

    /** created_at is stored as UTC wall-clock time. */
    private static Instant toInstant(Timestamp value) {
        return value == null ? null : value.toLocalDateTime().toInstant(ZoneOffset.UTC);
    }
}
