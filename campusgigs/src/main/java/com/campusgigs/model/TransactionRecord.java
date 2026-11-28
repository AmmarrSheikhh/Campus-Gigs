package com.campusgigs.model;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionRecord(int ledgerId, int gigId, int userId,
                                String type, BigDecimal amount,
                                LocalDateTime createdAt) implements Serializable {}
