package com.campusgigs.service;

import com.campusgigs.dao.NotificationRepository;
import com.campusgigs.model.Notification;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * In-portal notifications. Sending never breaks the action that triggered it: if the
 * notification cannot be stored (e.g. the table is missing) the failure is only logged.
 */
public class NotificationService {
    public record Inbox(int unread, List<Notification> items) {}

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationService.class);
    private static final int INBOX_SIZE = 30;

    private final NotificationRepository notifications;

    public NotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    /** A notifier that does nothing, for code paths and tests without notifications. */
    public static NotificationService disabled() {
        return new NotificationService(null);
    }

    public void notify(int userId, String type, String message, Integer gigId) {
        if (notifications == null) return;
        try {
            notifications.create(userId, type, message, gigId);
        } catch (RuntimeException ex) {
            LOGGER.warn("Unable to store {} notification for user {}", type, userId, ex);
        }
    }

    public Inbox inbox(int userId) {
        if (notifications == null) return new Inbox(0, List.of());
        return new Inbox(notifications.countUnread(userId),
                notifications.findRecent(userId, INBOX_SIZE));
    }

    public void markAllRead(int userId) {
        if (notifications != null) notifications.markAllRead(userId);
    }
}
