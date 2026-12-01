package com.campusgigs.model;

import java.time.Instant;

/** One chat message between two users. Timestamps are UTC instants. */
public record ChatMessage(int messageId, int senderId, int recipientId, String body,
                          boolean read, Instant createdAt) {}
