package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A client's request to buy tokens, approved by an administrator once the payment is confirmed. */
public record TokenRequest(int requestId, int userId, String userName, String userEmail,
                           BigDecimal amount, String paymentMethod, String paymentReference,
                           String note, String status, String adminName, String adminNote,
                           LocalDateTime createdAt, LocalDateTime decidedAt) {}
