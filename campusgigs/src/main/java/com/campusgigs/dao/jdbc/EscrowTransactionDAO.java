package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.EscrowRepository;
import com.campusgigs.model.CreateGigCommand;
import com.campusgigs.model.PaymentFailedException;
import com.campusgigs.service.dispute.PayoutAllocation;
import com.campusgigs.service.dispute.ResolutionStrategyRegistry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Supplier;

public class EscrowTransactionDAO implements EscrowRepository {
    private final Supplier<Connection> connections;
    private final ResolutionStrategyRegistry strategies;

    public EscrowTransactionDAO(Supplier<Connection> connections,
                                ResolutionStrategyRegistry strategies) {
        this.connections = connections;
        this.strategies = strategies;
    }

    public EscrowTransactionDAO(Supplier<Connection> connections) {
        this(connections, new ResolutionStrategyRegistry());
    }

    private void executeAtomic(Atomic action) {
        try (Connection connection = connections.get()) {
            connection.setAutoCommit(false);
            try {
                action.run(connection);
                connection.commit();
            } catch (Throwable ex) {
                connection.rollback();
                if (ex instanceof PaymentFailedException payment) throw payment;
                throw new PaymentFailedException("Payment transaction failed", ex);
            }
        } catch (SQLException ex) {
            throw new PaymentFailedException("Unable to access payment database", ex);
        }
    }

    @FunctionalInterface
    private interface Atomic { void run(Connection connection) throws Exception; }

    private static int exec(Connection connection, String sql, Object... parameters) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < parameters.length; i++) statement.setObject(i + 1, parameters[i]);
            return statement.executeUpdate();
        }
    }

    private static void require(int rows, String message) {
        if (rows != 1) throw new PaymentFailedException(message);
    }

    @Override
    public int createGigWithEscrow(CreateGigCommand command) {
        validate(command);
        final int[] gigId = {-1};
        executeAtomic(connection -> {
            require(exec(connection,
                    "UPDATE USERS SET token_balance = token_balance - ? " +
                            "WHERE user_id = ? AND token_balance >= ?",
                    command.budget(), command.clientId(), command.budget()),
                    "Insufficient balance or client not found");

            String insertGig = "INSERT INTO GIGS (client_id, title, description, budget_tokens, deadline, status, created_at) " +
                    "VALUES (?, ?, ?, ?, ?, 'OPEN', ?)";
            try (PreparedStatement statement = connection.prepareStatement(insertGig,
                    Statement.RETURN_GENERATED_KEYS)) {
                statement.setInt(1, command.clientId());
                statement.setString(2, command.title());
                statement.setString(3, command.description());
                statement.setBigDecimal(4, command.budget());
                statement.setObject(5, command.deadline());
                statement.setObject(6, LocalDateTime.now());
                require(statement.executeUpdate(), "Gig could not be created");
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) throw new PaymentFailedException("Gig id was not generated");
                    gigId[0] = keys.getInt(1);
                }
            }

            if (command.skillIds() != null) {
                for (int skillId : command.skillIds()) {
                    require(exec(connection,
                            "INSERT INTO GIG_SKILLS (gig_id, skill_id) VALUES (?, ?)",
                            gigId[0], skillId), "Gig skill could not be linked");
                }
            }
            require(exec(connection,
                    "INSERT INTO ESCROW_TRANSACTIONS (gig_id, client_id, freelancer_id, amount_tokens, status, created_at, updated_at) " +
                            "VALUES (?, ?, NULL, ?, 'HELD', ?, ?)",
                    gigId[0], command.clientId(), command.budget(), LocalDateTime.now(), LocalDateTime.now()),
                    "Escrow could not be created");
            require(exec(connection,
                    "INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at) " +
                            "VALUES (?, ?, 'LOCK', ?, NULL, ?)",
                    command.clientId(), gigId[0], command.budget(), LocalDateTime.now()),
                    "Ledger entry could not be created");
        });
        return gigId[0];
    }

    private void validate(CreateGigCommand command) {
        if (command == null || command.title() == null || command.title().isBlank()) {
            throw new IllegalArgumentException("Gig title is required");
        }
        if (command.budget() == null || command.budget().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Budget must be positive");
        }
        if (command.deadline() == null || command.deadline().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Deadline must be in the future");
        }
    }

    @Override
    public void cancelAndRefund(int gigId, int clientId) {
        executeAtomic(connection -> {
            require(exec(connection,
                    "UPDATE GIGS SET status = 'CANCELLED' WHERE gig_id = ? AND client_id = ? AND status = 'OPEN'",
                    gigId, clientId), "Gig is not open or caller is not its client");
            require(exec(connection,
                    "UPDATE ESCROW_TRANSACTIONS SET status = 'REFUNDED', updated_at = ? " +
                            "WHERE gig_id = ? AND status = 'HELD'",
                    LocalDateTime.now(), gigId), "Escrow is not held");
            BigDecimal amount = escrowAmount(connection, gigId);
            require(exec(connection,
                    "UPDATE USERS SET token_balance = token_balance + ? WHERE user_id = ?",
                    amount, clientId), "Client could not be refunded");
            require(exec(connection,
                    "INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at) " +
                            "VALUES (?, ?, 'REFUND', ?, NULL, ?)",
                    clientId, gigId, amount, LocalDateTime.now()),
                    "Refund ledger entry could not be created");
        });
    }

    @Override
    public void approveAndRelease(int gigId, int clientId) {
        executeAtomic(connection -> {
            require(exec(connection,
                    "UPDATE GIGS SET status = 'COMPLETED' " +
                            "WHERE gig_id = ? AND client_id = ? AND status = 'SUBMITTED'",
                    gigId, clientId), "Gig is not submitted or caller is not its client");
            require(exec(connection,
                    "UPDATE ESCROW_TRANSACTIONS SET status = 'RELEASED', updated_at = ? " +
                            "WHERE gig_id = ? AND status = 'HELD'",
                    LocalDateTime.now(), gigId), "Escrow is frozen or not held");
            BigDecimal amount = escrowAmount(connection, gigId);
            Integer freelancerId = queryInteger(connection,
                    "SELECT assigned_freelancer_id FROM GIGS WHERE gig_id = ?", gigId);
            if (freelancerId == null) throw new PaymentFailedException("Assigned freelancer is missing");
            require(exec(connection,
                    "UPDATE USERS SET token_balance = token_balance + ? WHERE user_id = ?",
                    amount, freelancerId), "Freelancer could not be paid");
            require(exec(connection,
                    "INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at) " +
                            "VALUES (?, ?, 'RELEASE', ?, NULL, ?)",
                    freelancerId, gigId, amount, LocalDateTime.now()),
                    "Release ledger entry could not be created");
        });
    }

    @Override
    public void freezeForDispute(int gigId, int userId, String reason) {
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Dispute reason is required");
        executeAtomic(connection -> {
            require(exec(connection,
                    "UPDATE GIGS SET status = 'DISPUTED' " +
                            "WHERE gig_id = ? AND status IN ('IN_PROGRESS','SUBMITTED') " +
                            "AND (client_id = ? OR assigned_freelancer_id = ?)",
                    gigId, userId, userId), "Caller cannot dispute this gig");
            require(exec(connection,
                    "UPDATE ESCROW_TRANSACTIONS SET status = 'FROZEN', updated_at = ? " +
                            "WHERE gig_id = ? AND status = 'HELD'",
                    LocalDateTime.now(), gigId), "Escrow is already frozen or unavailable");
            require(exec(connection,
                    "INSERT INTO DISPUTES (gig_id, raised_by_user_id, reason, status, created_at) " +
                            "VALUES (?, ?, ?, 'OPEN', ?)",
                    gigId, userId, reason, LocalDateTime.now()),
                    "Dispute could not be created");
        });
    }

    @Override
    public void resolveDispute(int disputeId, int adminId, String strategyCode,
                               BigDecimal percent, String notes) {
        executeAtomic(connection -> {
            Integer gigId = queryInteger(connection,
                    "SELECT gig_id FROM DISPUTES WHERE dispute_id = ? AND status = 'OPEN'",
                    disputeId);
            if (gigId == null) throw new PaymentFailedException("Dispute is missing or resolved");
            BigDecimal amount = escrowAmount(connection, gigId);
            PayoutAllocation allocation = strategies.require(strategyCode)
                    .allocate(amount.setScale(2, RoundingMode.HALF_UP), percent);

            require(exec(connection,
                    "UPDATE GIGS SET status = ? WHERE gig_id = ? AND status = 'DISPUTED'",
                    allocation.targetGigState(), gigId), "Gig is not disputed");
            require(exec(connection,
                    "UPDATE ESCROW_TRANSACTIONS SET status = ?, updated_at = ? " +
                            "WHERE gig_id = ? AND status = 'FROZEN'",
                    allocation.targetEscrowState(), LocalDateTime.now(), gigId),
                    "Frozen escrow is unavailable");

            Integer clientId = queryInteger(connection, "SELECT client_id FROM GIGS WHERE gig_id = ?", gigId);
            Integer freelancerId = queryInteger(connection,
                    "SELECT assigned_freelancer_id FROM GIGS WHERE gig_id = ?", gigId);

            if (allocation.freelancerAmount().signum() > 0) {
                require(exec(connection,
                        "UPDATE USERS SET token_balance = token_balance + ? WHERE user_id = ?",
                        allocation.freelancerAmount(), freelancerId),
                        "Freelancer payout failed");
                require(exec(connection,
                        "INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at) " +
                                "VALUES (?, ?, 'OVERRIDE', ?, NULL, ?)",
                        freelancerId, gigId, allocation.freelancerAmount(), LocalDateTime.now()),
                        "Freelancer override ledger entry failed");
            }
            if (allocation.clientAmount().signum() > 0) {
                require(exec(connection,
                        "UPDATE USERS SET token_balance = token_balance + ? WHERE user_id = ?",
                        allocation.clientAmount(), clientId),
                        "Client payout failed");
                require(exec(connection,
                        "INSERT INTO LEDGER_ENTRIES (user_id, gig_id, type, amount, balance_after, created_at) " +
                                "VALUES (?, ?, 'OVERRIDE', ?, NULL, ?)",
                        clientId, gigId, allocation.clientAmount(), LocalDateTime.now()),
                        "Client override ledger entry failed");
            }
            // Outcome columns feed the admin's resolved-dispute history.
            require(exec(connection,
                    "UPDATE DISPUTES SET status = 'RESOLVED', resolution_notes = ?, resolved_by_admin_id = ?, resolved_at = ?, " +
                            "resolution_type = ?, freelancer_amount = ?, client_amount = ? " +
                            "WHERE dispute_id = ? AND status = 'OPEN'",
                    notes, adminId, LocalDateTime.now(),
                    strategyCode.trim().toUpperCase(java.util.Locale.ROOT),
                    allocation.freelancerAmount(), allocation.clientAmount(), disputeId),
                    "Dispute could not be resolved");
        });
    }

    private static BigDecimal escrowAmount(Connection connection, int gigId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT amount_tokens FROM ESCROW_TRANSACTIONS WHERE gig_id = ?")) {
            statement.setInt(1, gigId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new PaymentFailedException("Escrow not found");
                return result.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
            }
        }
    }

    private static Integer queryInteger(Connection connection, String sql, int id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                int value = result.getInt(1);
                return result.wasNull() ? null : value;
            }
        }
    }
}
