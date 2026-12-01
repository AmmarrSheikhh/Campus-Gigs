package com.campusgigs.model;

import java.math.BigDecimal;

/** What an admin status change did, so the service can tell the people involved. */
public record StatusChangeResult(int transactionId, int gigId, String gigTitle, int clientId,
                                 Integer freelancerId, String fromStatus, String toStatus,
                                 BigDecimal amount) {}
