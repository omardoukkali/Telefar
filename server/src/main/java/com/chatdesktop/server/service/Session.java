package com.chatdesktop.server.service;

import com.chatdesktop.common.protocol.Packet;

public interface Session {
    boolean send(Packet packet);

    void close();
}