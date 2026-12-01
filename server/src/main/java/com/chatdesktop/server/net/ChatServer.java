package com.chatdesktop.server.net;

import com.chatdesktop.server.db.MessageDao;
import com.chatdesktop.server.db.UserDao;
import com.chatdesktop.server.service.AuthService;
import com.chatdesktop.server.service.ChatService;
import com.chatdesktop.server.service.SessionRegistry;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ChatServer {

    private static final Logger LOG = Logger.getLogger(ChatServer.class.getName());
    private static final int MAX_CLIENTS = 100;

    private final String host;
    private final int port;
    private final ExecutorService pool = Executors.newFixedThreadPool(MAX_CLIENTS);
    private final SessionRegistry registry = new SessionRegistry();
    private final AuthService auth;
    private final ChatService chat;

    private volatile boolean running;
    private ServerSocket serverSocket;

    public ChatServer(String host, int port) {
        this.host = host;
        this.port = port;
        UserDao users = new UserDao();
        this.auth = new AuthService(users);
        this.chat = new ChatService(users, new MessageDao(), registry);
    }

    public void start() throws IOException {
        serverSocket = new ServerSocket(port, 50, InetAddress.getByName(host));
        running = true;
        LOG.info("Serveur démarré sur " + host + ":" + port);

        while (running) {
            try {
                Socket client = serverSocket.accept();
                pool.execute(new ClientHandler(client, auth, chat, registry));
            } catch (SocketException e) {
                if (running) {
                    LOG.log(Level.WARNING, "Erreur lors de l'acceptation d'une connexion", e);
                }
            }
        }
    }

    public void stop() {
        running = false;
        pool.shutdownNow();
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
            // arrêt en cours
        }
    }
}