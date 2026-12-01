package com.campusgigs.dao;

import com.campusgigs.model.PasswordChangeRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Admin-approved password changes ("forgot password" when email isn't configured). */
public interface PasswordRequestRepository {
    /** Stores a new pending request, marking any older pending request for the user as REPLACED. */
    int create(int userId, String passwordHash, String note);

    /** Pending requests created after the given time (older ones count as expired). */
    List<PasswordChangeRequest> pending(LocalDateTime notBefore);

    Optional<PasswordChangeRequest> find(int requestId);

    /** Applies the stored password hash and marks the request APPROVED, atomically. */
    PasswordChangeRequest approve(int requestId, int adminId, LocalDateTime notBefore);

    PasswordChangeRequest reject(int requestId, int adminId, String adminNote);
}
