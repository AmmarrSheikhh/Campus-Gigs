package com.campusgigs.service;

import com.campusgigs.dao.EscrowRepository;
import com.campusgigs.service.dispute.ResolutionStrategyRegistry;
import java.math.BigDecimal;

public class DisputeService {
    private final EscrowRepository escrow;
    private final ResolutionStrategyRegistry strategies;

    public DisputeService(EscrowRepository escrow, ResolutionStrategyRegistry strategies) {
        this.escrow = escrow;
        this.strategies = strategies;
    }
    public void raise(int gigId, int userId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Dispute reason is required");
        }
        escrow.freezeForDispute(gigId, userId, reason);
    }
    public void resolve(int disputeId, int adminId, String strategyCode,
                        BigDecimal freelancerPercent, String notes) {
        strategies.require(strategyCode).validate(freelancerPercent);
        escrow.resolveDispute(disputeId, adminId, strategyCode,
                freelancerPercent, notes);
    }
}
