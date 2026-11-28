package com.campusgigs.test;

import com.campusgigs.dao.EscrowRepository;
import com.campusgigs.model.CreateGigCommand;
import com.campusgigs.service.DisputeService;
import com.campusgigs.service.dispute.ResolutionStrategyRegistry;
import com.campusgigs.service.dispute.SplitStrategy;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

    private static class NoOpEscrow implements EscrowRepository {
        @Override public int createGigWithEscrow(CreateGigCommand command) { return 1; }
        @Override public void cancelAndRefund(int gigId, int clientId) {}
        @Override public void approveAndRelease(int gigId, int clientId) {}
        @Override public void freezeForDispute(int gigId, int userId, String reason) {}
        @Override public void resolveDispute(int disputeId, int adminId, String strategyCode,
                                             BigDecimal percent, String notes) {}
    }
}
