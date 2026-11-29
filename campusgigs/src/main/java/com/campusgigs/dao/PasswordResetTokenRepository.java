package com.campusgigs.dao;

import java.time.Instant;

public interface PasswordResetTokenRepository {
    void replaceForUser(int userId, String tokenHash, Instant expiresAt);
    boolean consume(String tokenHash, Instant now, String newPasswordHash);
}
