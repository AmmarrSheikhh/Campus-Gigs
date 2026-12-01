package com.campusgigs.model;

import java.time.Instant;

/** The latest message and unread count for one chat partner. */
public record Conversation(int userId, String fullName, String role, boolean active,
                           String lastMessage, boolean lastFromMe, Instant lastAt, int unread) {}
