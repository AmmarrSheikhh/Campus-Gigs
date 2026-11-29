package com.campusgigs.dao;

import com.campusgigs.model.Notification;
import java.util.List;

public interface NotificationRepository {
    void create(int userId, String type, String message, Integer gigId);

    List<Notification> findRecent(int userId, int limit);

    int countUnread(int userId);

    void markAllRead(int userId);
}
