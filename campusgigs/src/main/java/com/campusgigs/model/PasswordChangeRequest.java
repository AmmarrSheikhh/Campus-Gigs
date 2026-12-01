package com.campusgigs.model;

import java.time.LocalDateTime;

/** A pending "forgot password" change waiting for an administrator. The new password is never exposed. */
public record PasswordChangeRequest(int requestId, int userId, String fullName, String email, String role,
                                    String note, String status, LocalDateTime createdAt) {}
