package com.campusgigs.test;

import com.campusgigs.dao.jdbc.EscrowTransactionDAO;
import com.campusgigs.model.CreateGigCommand;
import com.campusgigs.model.PaymentFailedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EscrowTransactionDAOTest {
    private Connection connection;
    private EscrowTransactionDAO escrow;

    @BeforeEach
    void setUp() throws Exception {
        connection = DriverManager.getConnection(
                "jdbc:h2:mem:escrow-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "sa", "");
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("CREATE TABLE USERS (user_id INT PRIMARY KEY, token_balance DECIMAL(12,2), account_status VARCHAR(20))");
            statement.execute("CREATE TABLE GIGS (gig_id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, client_id INT, assigned_freelancer_id INT, title VARCHAR(160), description VARCHAR(4000), budget_tokens DECIMAL(12,2), deadline TIMESTAMP, status VARCHAR(20), submission_notes VARCHAR(4000), created_at TIMESTAMP)");
            statement.execute("CREATE TABLE GIG_SKILLS (gig_id INT, skill_id INT)");
            statement.execute("CREATE TABLE ESCROW_TRANSACTIONS (transaction_id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, gig_id INT UNIQUE, client_id INT, freelancer_id INT, amount_tokens DECIMAL(12,2), status VARCHAR(20), created_at TIMESTAMP, updated_at TIMESTAMP)");
            statement.execute("CREATE TABLE LEDGER_ENTRIES (entry_id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, gig_id INT, user_id INT, type VARCHAR(20), amount DECIMAL(12,2), balance_after DECIMAL(12,2), created_at TIMESTAMP)");
            statement.execute("CREATE TABLE DISPUTES (dispute_id INT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, gig_id INT, raised_by_user_id INT, reason VARCHAR(4000), status VARCHAR(20), resolution_notes VARCHAR(4000), resolved_by_admin_id INT, created_at TIMESTAMP, resolved_at TIMESTAMP, resolution_type VARCHAR(10), freelancer_amount DECIMAL(12,2), client_amount DECIMAL(12,2))");
            statement.execute("INSERT INTO USERS (user_id, token_balance, account_status) VALUES (1, 1000.00, 'ACTIVE')");
            statement.execute("INSERT INTO USERS (user_id, token_balance, account_status) VALUES (2, 0.00, 'ACTIVE')");
        }
        escrow = new EscrowTransactionDAO(() -> {
            try {
                return DriverManager.getConnection(
                        "jdbc:h2:mem:escrow-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                        "sa", "");
            } catch (SQLException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    @Test
    void lockRefundAndRejectInsufficientBalance() throws SQLException {
        int gigId = escrow.createGigWithEscrow(new CreateGigCommand(
                1, "Fix printer", "Help in lab", new BigDecimal("250.00"),
                LocalDateTime.now().plusDays(2), List.of()));

        assertEquals(new BigDecimal("750.00"), balance(1));
        escrow.cancelAndRefund(gigId, 1);
        assertEquals(new BigDecimal("1000.00"), balance(1));

        assertThrows(PaymentFailedException.class,
                () -> escrow.createGigWithEscrow(new CreateGigCommand(
                        1, "Too expensive", "No", new BigDecimal("5000.00"),
                        LocalDateTime.now().plusDays(2), List.of())));
        assertEquals(new BigDecimal("1000.00"), balance(1));
    }

    @Test
    void forcedLedgerFailureRollsBackBalanceGigAndEscrow() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE LEDGER_ENTRIES");
        }

        assertThrows(PaymentFailedException.class,
                () -> escrow.createGigWithEscrow(new CreateGigCommand(
                        1, "Rollback gig", "Force final insert failure",
                        new BigDecimal("200.00"),
                        LocalDateTime.now().plusDays(2), List.of())));

        assertEquals(new BigDecimal("1000.00"), balance(1));
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM GIGS")) {
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                assertEquals(0, result.getInt(1));
            }
        }
    }

    @Test
    void releasePaysFreelancerAndFrozenEscrowCannotBeReleased() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Submitted', 'Work', 300.00, TIMESTAMP '2030-01-01 00:00:00', 'SUBMITTED', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (1, 1, 2, 300.00, 'HELD', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        }
        escrow.approveAndRelease(1, 1);
        assertEquals(new BigDecimal("1000.00"), balance(1));
        assertEquals(new BigDecimal("300.00"), balance(2));

        try (Statement statement = connection.createStatement()) {
            statement.execute("UPDATE ESCROW_TRANSACTIONS SET status = 'FROZEN' WHERE gig_id = 1");
            statement.execute("UPDATE GIGS SET status = 'SUBMITTED' WHERE gig_id = 1");
        }
        assertThrows(PaymentFailedException.class,
                () -> escrow.approveAndRelease(1, 1));
        assertEquals(new BigDecimal("300.00"), balance(2));
    }

    @Test
    void freezeFreezeRefundAndSplitDisputes() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Disputed', 'Work', 100.00, TIMESTAMP '2030-01-01 00:00:00', 'IN_PROGRESS', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (1, 1, 2, 100.00, 'HELD', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        }
        escrow.freezeForDispute(1, 1, "Freelancer did not deliver");
        assertEquals("DISPUTED", gigStatus(1));

        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO DISPUTES (gig_id, raised_by_user_id, reason, status, created_at) VALUES (1, 1, 'Not delivered', 'OPEN', CURRENT_TIMESTAMP)");
        }
        escrow.resolveDispute(1, 1, "SPLIT", new BigDecimal("70"), "70/30 split");
        assertEquals(new BigDecimal("1030.00"), balance(1));
        assertEquals(new BigDecimal("70.00"), balance(2));
        assertEquals("COMPLETED", gigStatus(1));
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT resolution_type, freelancer_amount, client_amount FROM DISPUTES WHERE status = 'RESOLVED'")) {
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                assertEquals("SPLIT", result.getString(1));
                assertEquals(new BigDecimal("70.00"), result.getBigDecimal(2).setScale(2));
                assertEquals(new BigDecimal("30.00"), result.getBigDecimal(3).setScale(2));
            }
        }
    }

    @Test
    void freezeRejectsBlankReasonAndResolvedDisputeCannotRepeat() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Dispute guard', 'Work', 50.00, TIMESTAMP '2030-01-01 00:00:00', 'SUBMITTED', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (1, 1, 2, 50.00, 'HELD', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        }
        assertThrows(IllegalArgumentException.class,
                () -> escrow.freezeForDispute(1, 1, " "));
        assertThrows(PaymentFailedException.class,
                () -> escrow.resolveDispute(999, 1, "REFUND", BigDecimal.ZERO, "missing"));
    }

    @Test
    void refundAndReleaseDisputePayoutsUpdateBalances() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Refund gig', 'Work', 40.00, TIMESTAMP '2030-01-01 00:00:00', 'DISPUTED', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (1, 1, 2, 40.00, 'FROZEN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO DISPUTES (gig_id, raised_by_user_id, reason, status, created_at) VALUES (1, 1, 'Refund', 'OPEN', CURRENT_TIMESTAMP)");
        }
        escrow.resolveDispute(1, 1, "REFUND", BigDecimal.ZERO, "Refund client");
        assertEquals(new BigDecimal("1040.00"), balance(1));
        assertEquals(new BigDecimal("0.00"), balance(2));

        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Release gig', 'Work', 60.00, TIMESTAMP '2030-01-01 00:00:00', 'DISPUTED', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (2, 1, 2, 60.00, 'FROZEN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO DISPUTES (gig_id, raised_by_user_id, reason, status, created_at) VALUES (2, 1, 'Release', 'OPEN', CURRENT_TIMESTAMP)");
        }
        escrow.resolveDispute(2, 1, "RELEASE", BigDecimal.ZERO, "Release freelancer");
        assertEquals(new BigDecimal("1040.00"), balance(1));
        assertEquals(new BigDecimal("60.00"), balance(2));
    }

    @Test
    void guardedWrongOwnerAndFrozenUpdatesRollbackSafely() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Guard gig', 'Work', 20.00, TIMESTAMP '2030-01-01 00:00:00', 'OPEN', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (1, 1, 2, 20.00, 'HELD', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
        }
        assertThrows(PaymentFailedException.class,
                () -> escrow.cancelAndRefund(1, 999));
        assertThrows(PaymentFailedException.class,
                () -> escrow.approveAndRelease(1, 999));
        assertThrows(PaymentFailedException.class,
                () -> escrow.freezeForDispute(1, 999, "not a party"));
        assertEquals(new BigDecimal("1000.00"), balance(1));
    }

    @Test
    void createGigRejectsInvalidCommandsAndUnknownEscrowGuards() throws SQLException {
        assertThrows(IllegalArgumentException.class,
                () -> escrow.createGigWithEscrow(null));
        assertThrows(IllegalArgumentException.class,
                () -> escrow.createGigWithEscrow(new CreateGigCommand(
                        1, " ", "bad", new BigDecimal("10"), LocalDateTime.now().plusDays(1), null)));
        assertThrows(IllegalArgumentException.class,
                () -> escrow.createGigWithEscrow(new CreateGigCommand(
                        1, "Valid", "bad", BigDecimal.ZERO,
                        LocalDateTime.now().plusDays(1), null)));
        assertThrows(IllegalArgumentException.class,
                () -> escrow.createGigWithEscrow(new CreateGigCommand(
                        1, "Valid", "bad", new BigDecimal("10"),
                        LocalDateTime.now().minusDays(1), null)));
        assertThrows(PaymentFailedException.class,
                () -> escrow.cancelAndRefund(999, 1));
        assertThrows(PaymentFailedException.class,
                () -> escrow.approveAndRelease(999, 1));
    }

    @Test
    void resolveAndFrozenGuardsRejectInvalidStateCombinations() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO GIGS (client_id, assigned_freelancer_id, title, description, budget_tokens, deadline, status, created_at) VALUES (1, 2, 'Frozen', 'Work', 15.00, TIMESTAMP '2030-01-01 00:00:00', 'DISPUTED', CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) VALUES (1, 1, 2, 15.00, 'FROZEN', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)");
            statement.execute("INSERT INTO DISPUTES (gig_id, raised_by_user_id, reason, status, created_at) VALUES (1, 1, 'Frozen', 'OPEN', CURRENT_TIMESTAMP)");
        }
        assertThrows(PaymentFailedException.class,
                () -> escrow.freezeForDispute(1, 1, "Already disputed"));
        assertThrows(PaymentFailedException.class,
                () -> escrow.resolveDispute(1, 1, "SPLIT",
                        new BigDecimal("-1"), "invalid"));
    }

    @Test
    void skillLinkMissingFreelancerAndMissingEscrowGuards() throws SQLException {
        int gigId = escrow.createGigWithEscrow(new CreateGigCommand(
                1, "Skill gig", "Links skills", new BigDecimal("25"),
                LocalDateTime.now().plusDays(1), List.of(7, 8)));
        assertEquals(new BigDecimal("975.00"), balance(1));

        try (Statement statement = connection.createStatement()) {
            statement.execute("UPDATE GIGS SET status = 'SUBMITTED', assigned_freelancer_id = NULL WHERE gig_id = " + gigId);
        }
        assertThrows(PaymentFailedException.class,
                () -> escrow.approveAndRelease(gigId, 1));

        try (Statement statement = connection.createStatement()) {
            statement.execute("DELETE FROM ESCROW_TRANSACTIONS WHERE gig_id = " + gigId);
        }
        assertThrows(PaymentFailedException.class,
                () -> escrow.cancelAndRefund(gigId, 1));
    }

    private String gigStatus(int gigId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT status FROM GIGS WHERE gig_id = ?")) {
            statement.setInt(1, gigId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getString(1);
            }
        }
    }

    private BigDecimal balance(int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT token_balance FROM USERS WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getBigDecimal(1).setScale(2);
            }
        }
    }
}
