package com.chatdesktop.common.protocol;

import com.chatdesktop.common.model.Message;
import com.chatdesktop.common.model.User;

import java.io.Serializable;
import java.util.List;

public sealed interface Packet extends Serializable {

    // ---- Client -> Serveur ----

    record RegisterRequest(String username, String password) implements Packet {
        @Override
        public String toString() {
            return "RegisterRequest[username=" + username + ", password=***]";
        }
    }

    record LoginRequest(String username, String password) implements Packet {
        @Override
        public String toString() {
            return "LoginRequest[username=" + username + ", password=***]";
        }
    }

    record SendMessageRequest(long receiverId, String content) implements Packet {
    }

    record HistoryRequest(long otherUserId) implements Packet {
    }

    record UsersRequest() implements Packet {
    }

    // ---- Serveur -> Client ----

    record AuthResponse(User user) implements Packet {
    }

    record ErrorResponse(String message) implements Packet {
    }

    record MessageEvent(Message message) implements Packet {
    }

    record HistoryResponse(List<Message> messages) implements Packet {
    }

    record UsersResponse(List<User> users) implements Packet {
    }
}