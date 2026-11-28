package com.campusgigs.dao;

import com.campusgigs.model.CreateGigCommand;
import java.math.BigDecimal;

public interface EscrowRepository {
    int createGigWithEscrow(CreateGigCommand command);
    void cancelAndRefund(int gigId, int clientId);
    void approveAndRelease(int gigId, int clientId);
    void freezeForDispute(int gigId, int userId, String reason);
    void resolveDispute(int disputeId, int adminId, String strategyCode,
                        BigDecimal freelancerPercent, String notes);
}
