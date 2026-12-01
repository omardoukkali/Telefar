package com.chatdesktop.server.service;

import com.chatdesktop.common.model.Message;
import com.chatdesktop.common.model.MessageStatus;
import com.chatdesktop.common.model.User;
import com.chatdesktop.common.protocol.Packet;
import com.chatdesktop.server.db.MessageDao;
import com.chatdesktop.server.db.UserDao;

import java.util.List;

public class ChatService {

    private static final int MAX_CONTENT_LENGTH = 2000;

    private final UserDao userDao;
    private final MessageDao messageDao;
    private final SessionRegistry registry;

    public ChatService(UserDao userDao, MessageDao messageDao, SessionRegistry registry) {
        this.userDao = userDao;
        this.messageDao = messageDao;
        this.registry = registry;
    }

    public Message send(User sender, long receiverId, String content) {
        if (content == null || content.isBlank()) {
            throw new ValidationException("Le message est vide");
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new ValidationException("Message trop long (" + MAX_CONTENT_LENGTH + " caractères maximum)");
        }
        if (receiverId == sender.getId()) {
            throw new ValidationException("Vous ne pouvez pas vous écrire à vous-même");
        }
        if (userDao.findById(receiverId).isEmpty()) {
            throw new ValidationException("Destinataire introuvable");
        }

        Message saved = messageDao.save(new Message(0, sender.getId(), receiverId, content));

        boolean delivered = registry.find(receiverId)
                .map(session -> session.send(new Packet.MessageEvent(saved)))
                .orElse(false);
        if (delivered) {
            saved.setStatus(MessageStatus.DELIVERED);
            messageDao.updateStatus(saved.getId(), MessageStatus.DELIVERED);
        }
        return saved;
    }

    public List<Message> history(User me, long otherUserId) {
        return messageDao.findConversation(me.getId(), otherUserId);
    }

    public List<User> users(User me) {
        return userDao.findAll().stream()
                .filter(u -> u.getId() != me.getId())
                .toList();
    }
}