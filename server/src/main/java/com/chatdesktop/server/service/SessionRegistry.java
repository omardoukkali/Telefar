package com.chatdesktop.server.service;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class SessionRegistry {

    private final ConcurrentMap<Long, Session> sessions = new ConcurrentHashMap<>();

    public void register(long userId, Session session) {
        Session previous = sessions.put(userId, session);
        if (previous != null && previous != session) {
            previous.close();
        }
    }

    public void unregister(long userId, Session session) {
        sessions.remove(userId, session);
    }

    public Optional<Session> find(long userId) {
        return Optional.ofNullable(sessions.get(userId));
    }
}