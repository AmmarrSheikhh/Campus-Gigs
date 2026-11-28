package com.campusgigs.test;

import com.campusgigs.dao.EscrowRepository;
import com.campusgigs.model.CreateGigCommand;
import com.campusgigs.service.DisputeService;
import com.campusgigs.service.EscrowPaymentService;
import com.campusgigs.service.LedgerService;
import com.campusgigs.service.dispute.ResolutionStrategyRegistry;
import com.campusgigs.service.dispute.SplitStrategy;
import com.campusgigs.model.LedgerEntry;
import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.service.dispute.ReleaseStrategy;
import com.campusgigs.service.dispute.RefundStrategy;
import com.campusgigs.service.dispute.PayoutAllocation;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisputeServiceTest {
    @Test
    void splitUsesHalfUpAndSumsToEscrow() {
        var allocation = new SplitStrategy().allocate(new BigDecimal("10.01"),
                new BigDecimal("70"));
        assertEquals(new BigDecimal("7.01"), allocation.freelancerAmount());
        assertEquals(new BigDecimal("3.00"), allocation.clientAmount());
        assertEquals(new BigDecimal("10.01"),
                allocation.freelancerAmount().add(allocation.clientAmount()));
    }

    @Test
    void rejectsBlankReasonAndInvalidPercent() {
        EscrowRepository escrow = new NoOpEscrow();
        DisputeService disputes = new DisputeService(escrow, new ResolutionStrategyRegistry());
        assertThrows(IllegalArgumentException.class,
                () -> disputes.raise(1, 2, " "));
        assertThrows(IllegalArgumentException.class,
                () -> disputes.resolve(1, 3, "SPLIT", new BigDecimal("101"), "notes"));
    }

    @Test
    void strategiesAllocateExactPayoutsAndRegistryLoadsAllTypes() {
        ResolutionStrategyRegistry registry = new ResolutionStrategyRegistry();
        PayoutAllocation release = registry.require("release")
                .allocate(new BigDecimal("100.00"), BigDecimal.ZERO);
        PayoutAllocation refund = registry.require("REFUND")
                .allocate(new BigDecimal("100.00"), BigDecimal.ZERO);
        PayoutAllocation split = registry.require("SPLIT")
                .allocate(new BigDecimal("10.01"), new BigDecimal("70"));
        assertEquals(new BigDecimal("100.00"), release.freelancerAmount());
        assertEquals(new BigDecimal("100.00"), refund.clientAmount());
        assertEquals(new BigDecimal("7.01"), split.freelancerAmount());
        assertEquals(new BigDecimal("3.00"), split.clientAmount());
        assertThrows(IllegalArgumentException.class, () -> registry.require("UNKNOWN"));
    }

    @Test
    void escrowAndLedgerServicesDelegateToRepositories() {
        NoOpEscrow escrow = new NoOpEscrow();
        EscrowPaymentService payments = new EscrowPaymentService(escrow);
        payments.freeze(4, 2, "work quality");
        payments.approve(4, 1);
        payments.cancel(4, 1);

        LedgerReadRepository ledger = new LedgerReadRepository() {
            @Override public List<LedgerEntry> findByUser(int userId) { return List.of(); }
            @Override public List<LedgerEntry> findAllChronological() { return List.of(); }
        };
        LedgerService ledgerService = new LedgerService(ledger);
        assertTrue(ledgerService.forUser(2).isEmpty());
        assertTrue(ledgerService.allChronological().isEmpty());
    }

    @Test
    void splitAndValidationCoverBoundaryPercentages() {
        SplitStrategy split = new SplitStrategy();
        assertEquals(new BigDecimal("0.00"),
                split.allocate(new BigDecimal("10.01"), BigDecimal.ZERO).freelancerAmount());
        assertEquals(new BigDecimal("10.01"),
                split.allocate(new BigDecimal("10.01"), new BigDecimal("100")).freelancerAmount());
        assertThrows(IllegalArgumentException.class,
                () -> split.allocate(new BigDecimal("10.01"), null));
        assertThrows(IllegalArgumentException.class,
                () -> split.allocate(new BigDecimal("10.01"), new BigDecimal("-0.01")));
        new ReleaseStrategy().validate(null);
        new RefundStrategy().validate(null);
    }

    private static class NoOpEscrow implements EscrowRepository {
        @Override public int createGigWithEscrow(CreateGigCommand command) { return 1; }
        @Override public void cancelAndRefund(int gigId, int clientId) {}
        @Override public void approveAndRelease(int gigId, int clientId) {}
        @Override public void freezeForDispute(int gigId, int userId, String reason) {}
        @Override public void resolveDispute(int disputeId, int adminId, String strategyCode,
                                             BigDecimal percent, String notes) {}
    }
}
