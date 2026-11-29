package com.campusgigs.model;

import java.time.LocalDateTime;

/**
 * An in-portal notification.
 *
 * @param type e.g. NEW_APPLICATION, HIRE_REQUEST, HIRED, HIRE_ACCEPTED, HIRE_DECLINED,
 *             WORK_SUBMITTED, WORK_APPROVED, NEW_REVIEW
 */
public record Notification(int notificationId, int userId, String type, String message,
                           Integer gigId, boolean read, LocalDateTime createdAt) {}
