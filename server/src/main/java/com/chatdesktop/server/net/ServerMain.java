package com.chatdesktop.server.net;

import com.chatdesktop.server.db.DatabaseConnection;

import java.sql.Connection;
import java.util.logging.Logger;

public class ServerMain {

    private static final Logger LOG = Logger.getLogger(ServerMain.class.getName());

    public static void main(String[] args) throws Exception {
        String host = System.getenv().getOrDefault("SERVER_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("SERVER_PORT", "9000"));

        try (Connection ignored = DatabaseConnection.get()) {
            LOG.info("Base de données joignable");
        }

        ChatServer server = new ChatServer(host, port);
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        server.start();
    }
}