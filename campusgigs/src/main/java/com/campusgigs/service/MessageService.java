package com.campusgigs.service;

import com.campusgigs.dao.MessageRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.Administrator;
import com.campusgigs.model.ChatContact;
import com.campusgigs.model.ChatMessage;
import com.campusgigs.model.Client;
import com.campusgigs.model.Conversation;
import com.campusgigs.model.Freelancer;
import com.campusgigs.model.User;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Direct chat. Clients and freelancers can message each other, and anyone can message an
 * administrator (admins can message anyone). Two clients or two freelancers cannot chat.
 */
public class MessageService {
    public record Thread(ChatContact with, boolean canReply, List<ChatMessage> messages) {}

    static final int MAX_LENGTH = 2000;
    private static final int THREAD_SIZE = 300;

    private final UserRepository users;
    private final MessageRepository messages;

    public MessageService(UserRepository users, MessageRepository messages) {
        this.users = Objects.requireNonNull(users);
        this.messages = Objects.requireNonNull(messages);
    }

    public ChatMessage send(int senderId, int recipientId, String body) {
        User sender = requireActive(senderId);
        String text = body == null ? "" : body.strip();
        if (text.isEmpty()) throw new IllegalArgumentException("Write a message first");
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("Messages can be at most " + MAX_LENGTH + " characters");
        }
        if (senderId == recipientId) throw new IllegalArgumentException("You can't message yourself");
        User recipient = users.findById(recipientId);
        if (recipient == null) throw new NoSuchElementException("User not found");
        if (!recipient.isActive()) throw new IllegalStateException(recipient.getFullName()
                + "'s account is not active, so they can't receive messages");
        if (!canChat(sender, recipient)) {
            throw new SecurityException("Clients and freelancers can message each other or an admin");
        }
        return messages.send(senderId, recipientId, text);
    }

    /** Opens a conversation and marks the other person's messages as read. */
    public Thread thread(int userId, int otherId) {
        User me = requireActive(userId);
        User other = users.findById(otherId);
        if (other == null || otherId == userId) throw new NoSuchElementException("User not found");
        if (!canChat(me, other)) {
            throw new SecurityException("Clients and freelancers can message each other or an admin");
        }
        messages.markRead(userId, otherId);
        return new Thread(contact(other), other.isActive(), messages.thread(userId, otherId, THREAD_SIZE));
    }

    public List<Conversation> conversations(int userId) {
        requireActive(userId);
        return messages.conversations(userId);
    }

    public int unread(int userId) {
        return messages.countUnread(userId);
    }

    /** People you can start a new chat with. */
    public List<ChatContact> contacts(int userId) {
        User me = requireActive(userId);
        return me instanceof Administrator ? messages.allContacts(userId) : messages.workContacts(userId);
    }

    static boolean canChat(User a, User b) {
        if (a instanceof Administrator || b instanceof Administrator) return true;
        return (a instanceof Client && b instanceof Freelancer) || (a instanceof Freelancer && b instanceof Client);
    }

    private User requireActive(int userId) {
        User user = users.findById(userId);
        if (user == null || !user.isActive()) throw new SecurityException("Authentication required");
        return user;
    }

    private static ChatContact contact(User user) {
        return new ChatContact(user.getUserId(), user.getFullName(), user.roleCode(), user.isActive());
    }
}
