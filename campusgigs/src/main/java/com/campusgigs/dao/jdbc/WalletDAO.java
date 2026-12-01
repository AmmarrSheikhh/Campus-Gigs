package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.WalletRepository;
import com.campusgigs.model.TokenRequest;
import com.campusgigs.model.WalletAdjustment;
import com.campusgigs.model.WalletView;
import com.campusgigs.util.JDBCConnectionManager;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

public final class WalletDAO implements WalletRepository {
    private static final Set<String> ROLES = Set.of("CLIENT", "FREELANCER", "ADMINISTRATOR");
    private static final Set<String> STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");

    private static final String WALLET_BASE = """
            SELECT u.user_id, u.full_name, u.email, u.role, u.account_status, u.token_balance,
                   COALESCE((SELECT SUM(e.amount_tokens) FROM ESCROW_TRANSACTIONS e
                             WHERE e.client_id = u.user_id AND e.status IN ('HELD','FROZEN')), 0) AS in_escrow,
                   COALESCE((SELECT SUM(r.amount) FROM TOKEN_REQUESTS r
                             WHERE r.user_id = u.user_id AND r.status = 'APPROVED'), 0) AS purchased,
                   (SELECT COUNT(*) FROM TOKEN_REQUESTS r
                    WHERE r.user_id = u.user_id AND r.status = 'PENDING') AS pending_requests
            FROM USERS u
            """;
    private static final String WALLETS = WALLET_BASE + """
            WHERE u.account_status <> 'DELETED'
              AND (? = 'ALL' OR u.role = ?)
              AND (? = '' OR LOWER(u.full_name) LIKE ? OR LOWER(u.email) LIKE ?)
            ORDER BY u.role, u.full_name
            LIMIT ?
            """;
    private static final String WALLET_BY_ID = WALLET_BASE + " WHERE u.user_id = ?";
    private static final String ADJUSTMENTS = """
            SELECT w.adjustment_id, w.user_id, w.amount, w.balance_after, w.reason, a.full_name AS admin_name,
                   w.request_id, w.created_at
            FROM WALLET_ADJUSTMENTS w
            LEFT JOIN USERS a ON a.user_id = w.admin_id
            WHERE w.user_id = ?
            ORDER BY w.created_at DESC, w.adjustment_id DESC
            LIMIT 200
            """;
    private static final String REQUEST_BASE = """
            SELECT r.request_id, r.user_id, u.full_name AS user_name, u.email AS user_email, r.amount,
                   r.payment_method, r.payment_reference, r.note, r.status, a.full_name AS admin_name,
                   r.admin_note, r.created_at, r.decided_at
            FROM TOKEN_REQUESTS r
            JOIN USERS u ON u.user_id = r.user_id
            LEFT JOIN USERS a ON a.user_id = r.admin_id
            """;
    private static final String REQUESTS = REQUEST_BASE
            + " WHERE (? = 'ALL' OR r.status = ?) ORDER BY r.created_at DESC, r.request_id DESC LIMIT ?";
    private static final String REQUESTS_FOR_USER = REQUEST_BASE
            + " WHERE r.user_id = ? ORDER BY r.created_at DESC, r.request_id DESC LIMIT 50";
    private static final String REQUEST_BY_ID = REQUEST_BASE + " WHERE r.request_id = ?";

    private static final String CREDIT = """
            UPDATE USERS SET token_balance = token_balance + ?
            WHERE user_id = ? AND account_status <> 'DELETED' AND token_balance + ? >= 0
            """;
    private static final String BALANCE = "SELECT token_balance, account_status FROM USERS WHERE user_id = ?";
    private static final String INSERT_ADJUSTMENT = """
            INSERT INTO WALLET_ADJUSTMENTS (user_id, amount, balance_after, reason, admin_id, request_id, created_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String INSERT_REQUEST = """
            INSERT INTO TOKEN_REQUESTS (user_id, amount, payment_method, payment_reference, note, status, created_at)
            VALUES (?, ?, ?, ?, ?, 'PENDING', ?)
            """;
    private static final String COUNT_PENDING =
            "SELECT COUNT(*) FROM TOKEN_REQUESTS WHERE user_id = ? AND status = 'PENDING'";
    private static final String LOCK_REQUEST = """
            SELECT user_id, amount, status, payment_method, payment_reference
            FROM TOKEN_REQUESTS WHERE request_id = ? FOR UPDATE
            """;
    private static final String DECIDE = """
            UPDATE TOKEN_REQUESTS SET status = ?, admin_id = ?, admin_note = ?, decided_at = ?
            WHERE request_id = ? AND status = 'PENDING'
            """;

    private final Supplier<Connection> connections;

    public WalletDAO() {
        this(JDBCConnectionManager::getUncheckedConnection);
    }

    public WalletDAO(Supplier<Connection> connections) {
        this.connections = Objects.requireNonNull(connections);
    }

    @Override
    public List<WalletView> wallets(String role, String query, int limit) {
        String r = role == null || role.isBlank() ? "ALL" : role.trim().toUpperCase(Locale.ROOT);
        if (!"ALL".equals(r) && !ROLES.contains(r)) throw new IllegalArgumentException("Unknown role");
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        String like = "%" + q.replace("%", "").replace("_", "") + "%";
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(WALLETS)) {
            statement.setString(1, r);
            statement.setString(2, r);
            statement.setString(3, q);
            statement.setString(4, like);
            statement.setString(5, like);
            statement.setInt(6, limit);
            List<WalletView> wallets = new ArrayList<>();
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) wallets.add(wallet(rs));
            }
            return wallets;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load wallets", ex);
        }
    }

    @Override
    public Optional<WalletView.Details> details(int userId) {
        try (Connection connection = connections.get()) {
            WalletView wallet;
            try (PreparedStatement statement = connection.prepareStatement(WALLET_BY_ID)) {
                statement.setInt(1, userId);
                try (ResultSet rs = statement.executeQuery()) {
                    if (!rs.next()) return Optional.empty();
                    wallet = wallet(rs);
                }
            }
            List<WalletAdjustment> adjustments = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(ADJUSTMENTS)) {
                statement.setInt(1, userId);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        int request = rs.getInt("request_id");
                        Integer requestId = rs.wasNull() ? null : request;
                        adjustments.add(new WalletAdjustment(rs.getInt("adjustment_id"), rs.getInt("user_id"),
                                rs.getBigDecimal("amount"), rs.getBigDecimal("balance_after"), rs.getString("reason"),
                                rs.getString("admin_name"), requestId, time(rs, "created_at")));
                    }
                }
            }
            return Optional.of(new WalletView.Details(wallet, adjustments, requestsForUser(connection, userId)));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load the wallet", ex);
        }
    }

    @Override
    public BigDecimal adjust(int userId, int adminId, BigDecimal delta, String reason) {
        return inTransaction(connection -> applyAdjustment(connection, userId, adminId, delta, reason, null));
    }

    @Override
    public int createRequest(int userId, BigDecimal amount, String method, String reference, String note) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(INSERT_REQUEST,
                     Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setBigDecimal(2, amount);
            statement.setString(3, method);
            statement.setString(4, reference);
            statement.setString(5, note);
            statement.setTimestamp(6, Timestamp.valueOf(LocalDateTime.now()));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new IllegalStateException("Request id was not generated");
                return keys.getInt(1);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to save the token request", ex);
        }
    }

    @Override
    public int countPending(int userId) {
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(COUNT_PENDING)) {
            statement.setInt(1, userId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load token requests", ex);
        }
    }

    @Override
    public List<TokenRequest> requestsForUser(int userId) {
        try (Connection connection = connections.get()) {
            return requestsForUser(connection, userId);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load token requests", ex);
        }
    }

    @Override
    public List<TokenRequest> requests(String status, int limit) {
        String s = status == null || status.isBlank() ? "PENDING" : status.trim().toUpperCase(Locale.ROOT);
        if (!"ALL".equals(s) && !STATUSES.contains(s)) throw new IllegalArgumentException("Unknown request status");
        try (Connection connection = connections.get();
             PreparedStatement statement = connection.prepareStatement(REQUESTS)) {
            statement.setString(1, s);
            statement.setString(2, s);
            statement.setInt(3, limit);
            return readRequests(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to load token requests", ex);
        }
    }

    @Override
    public TokenRequest decide(int requestId, int adminId, boolean approve, String adminNote) {
        return inTransaction(connection -> {
            int userId;
            BigDecimal amount;
            String method;
            String reference;
            try (PreparedStatement lock = connection.prepareStatement(LOCK_REQUEST)) {
                lock.setInt(1, requestId);
                try (ResultSet rs = lock.executeQuery()) {
                    if (!rs.next()) throw new NoSuchElementException("Token request not found");
                    if (!"PENDING".equals(rs.getString("status"))) {
                        throw new IllegalStateException("This request was already "
                                + rs.getString("status").toLowerCase(Locale.ROOT));
                    }
                    userId = rs.getInt("user_id");
                    amount = rs.getBigDecimal("amount");
                    method = rs.getString("payment_method");
                    reference = rs.getString("payment_reference");
                }
            }
            LocalDateTime now = LocalDateTime.now();
            try (PreparedStatement update = connection.prepareStatement(DECIDE)) {
                update.setString(1, approve ? "APPROVED" : "REJECTED");
                update.setInt(2, adminId);
                update.setString(3, adminNote);
                update.setTimestamp(4, Timestamp.valueOf(now));
                update.setInt(5, requestId);
                if (update.executeUpdate() != 1) throw new IllegalStateException("This request was already decided");
            }
            if (approve) {
                applyAdjustment(connection, userId, adminId, amount,
                        "Token purchase #" + requestId + " approved (" + method + " · " + reference + ")", requestId);
            }
            try (PreparedStatement statement = connection.prepareStatement(REQUEST_BY_ID)) {
                statement.setInt(1, requestId);
                return readRequests(statement).get(0);
            }
        });
    }

    private BigDecimal applyAdjustment(Connection connection, int userId, int adminId, BigDecimal delta,
                                       String reason, Integer requestId) throws SQLException {
        BigDecimal amount = delta.setScale(2, RoundingMode.HALF_UP);
        int rows;
        try (PreparedStatement credit = connection.prepareStatement(CREDIT)) {
            credit.setBigDecimal(1, amount);
            credit.setInt(2, userId);
            credit.setBigDecimal(3, amount);
            rows = credit.executeUpdate();
        }
        BigDecimal balance;
        String status;
        try (PreparedStatement read = connection.prepareStatement(BALANCE)) {
            read.setInt(1, userId);
            try (ResultSet rs = read.executeQuery()) {
                if (!rs.next()) throw new NoSuchElementException("User not found");
                balance = rs.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
                status = rs.getString(2);
            }
        }
        if (rows != 1) {
            if ("DELETED".equals(status)) throw new IllegalStateException("This account was deleted");
            throw new IllegalStateException("That would take the balance below zero. They have "
                    + balance.stripTrailingZeros().toPlainString() + " tokens.");
        }
        try (PreparedStatement insert = connection.prepareStatement(INSERT_ADJUSTMENT)) {
            insert.setInt(1, userId);
            insert.setBigDecimal(2, amount);
            insert.setBigDecimal(3, balance);
            insert.setString(4, reason);
            insert.setInt(5, adminId);
            insert.setObject(6, requestId);
            insert.setTimestamp(7, Timestamp.valueOf(LocalDateTime.now()));
            insert.executeUpdate();
        }
        return balance;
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
            throw new IllegalStateException("The wallet change could not be saved. Nothing was changed.", ex);
        }
    }

    private static List<TokenRequest> requestsForUser(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(REQUESTS_FOR_USER)) {
            statement.setInt(1, userId);
            return readRequests(statement);
        }
    }

    private static List<TokenRequest> readRequests(PreparedStatement statement) throws SQLException {
        List<TokenRequest> requests = new ArrayList<>();
        try (ResultSet rs = statement.executeQuery()) {
            while (rs.next()) {
                requests.add(new TokenRequest(rs.getInt("request_id"), rs.getInt("user_id"),
                        rs.getString("user_name"), rs.getString("user_email"), rs.getBigDecimal("amount"),
                        rs.getString("payment_method"), rs.getString("payment_reference"), rs.getString("note"),
                        rs.getString("status"), rs.getString("admin_name"), rs.getString("admin_note"),
                        time(rs, "created_at"), time(rs, "decided_at")));
            }
        }
        return requests;
    }

    private static WalletView wallet(ResultSet rs) throws SQLException {
        return new WalletView(rs.getInt("user_id"), rs.getString("full_name"), rs.getString("email"),
                rs.getString("role"), rs.getString("account_status"), rs.getBigDecimal("token_balance"),
                rs.getBigDecimal("in_escrow"), rs.getBigDecimal("purchased"), rs.getInt("pending_requests"));
    }

    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }
}
