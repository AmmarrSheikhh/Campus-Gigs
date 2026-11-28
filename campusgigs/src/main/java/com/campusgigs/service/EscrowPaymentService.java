package com.campusgigs.service;

import com.campusgigs.dao.EscrowRepository;
import com.campusgigs.model.CreateGigCommand;
import java.math.BigDecimal;

public class EscrowPaymentService {
    private final EscrowRepository escrow;

    public EscrowPaymentService(EscrowRepository escrow) {
        this.escrow = escrow;
    }
    public int createGig(CreateGigCommand command) {
        return escrow.createGigWithEscrow(command);
    }
    public void cancel(int gigId, int clientId) { escrow.cancelAndRefund(gigId, clientId); }
    public void approve(int gigId, int clientId) { escrow.approveAndRelease(gigId, clientId); }
    public void freeze(int gigId, int userId, String reason) {
        escrow.freezeForDispute(gigId, userId, reason);
    }
    public void resolve(int disputeId, int adminId, String code,
                        BigDecimal percent, String notes) {
        escrow.resolveDispute(disputeId, adminId, code, percent, notes);
    }
}
