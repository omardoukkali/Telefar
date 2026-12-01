package com.chatdesktop.server.service;

import com.chatdesktop.common.model.User;
import com.chatdesktop.server.db.MessageDao;
import com.chatdesktop.server.db.UserDao;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatServiceTest {

    private final ChatService chat = new ChatService(new UserDao(), new MessageDao(), new SessionRegistry());
    private final User alice = new User(1, "alice");

    @Test
    void sendRejectsBlankMessage() {
        assertThrows(ValidationException.class, () -> chat.send(alice, 2, "   "));
    }

    @Test
    void sendRejectsTooLongMessage() {
        assertThrows(ValidationException.class, () -> chat.send(alice, 2, "a".repeat(2001)));
    }

    @Test
    void sendRejectsMessageToSelf() {
        assertThrows(ValidationException.class, () -> chat.send(alice, 1, "salut"));
    }
}