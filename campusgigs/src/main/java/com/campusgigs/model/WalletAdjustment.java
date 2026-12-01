package com.campusgigs.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** An administrator's change to a wallet: positive adds tokens, negative removes them. */
public record WalletAdjustment(int adjustmentId, int userId, BigDecimal amount, BigDecimal balanceAfter,
                               String reason, String adminName, Integer requestId, LocalDateTime createdAt) {}
