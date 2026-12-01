package com.campusgigs.dao;

import com.campusgigs.model.ChatContact;
import com.campusgigs.model.ChatMessage;
import com.campusgigs.model.Conversation;
import java.util.List;

public interface MessageRepository {
    ChatMessage send(int senderId, int recipientId, String body);

    /** The most recent messages between two users, oldest first. */
    List<ChatMessage> thread(int userId, int otherId, int limit);

    void markRead(int userId, int fromUserId);

    /** One row per chat partner, most recent conversation first. */
    List<Conversation> conversations(int userId);

    int countUnread(int userId);

    /** Active users this person has worked with (plus every administrator). */
    List<ChatContact> workContacts(int userId);

    /** Every active user except this one, for administrators. */
    List<ChatContact> allContacts(int userId);
}
