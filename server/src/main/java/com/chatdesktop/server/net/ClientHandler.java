package com.chatdesktop.server.net;

import com.chatdesktop.common.model.Message;
import com.chatdesktop.common.model.User;
import com.chatdesktop.common.protocol.Packet;
import com.chatdesktop.common.protocol.SerializationFilters;
import com.chatdesktop.server.db.DataAccessException;
import com.chatdesktop.server.db.UsernameAlreadyExistsException;
import com.chatdesktop.server.service.AuthService;
import com.chatdesktop.server.service.ChatService;
import com.chatdesktop.server.service.Session;
import com.chatdesktop.server.service.SessionRegistry;

import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.chatdesktop.server.service.ValidationException;

public class ClientHandler implements Runnable, Session {

    private static final Logger LOG = Logger.getLogger(ClientHandler.class.getName());
    private static final int LOGIN_TIMEOUT_MS = 30_000;

    private final Socket socket;
    private final AuthService auth;
    private final ChatService chat;
    private final SessionRegistry registry;

    private ObjectOutputStream out;
    private volatile User user;

    public ClientHandler(Socket socket, AuthService auth, ChatService chat, SessionRegistry registry) {
        this.socket = socket;
        this.auth = auth;
        this.chat = chat;
        this.registry = registry;
    }

    @Override
    public void run() {
        try (socket) {
            socket.setSoTimeout(LOGIN_TIMEOUT_MS);
            out = new ObjectOutputStream(socket.getOutputStream());
            out.flush();
            ObjectInputStream in = new ObjectInputStream(socket.getInputStream());
            in.setObjectInputFilter(SerializationFilters.PROTOCOL);

            while (!socket.isClosed()) {
                Object received = in.readObject();
                if (received instanceof Packet packet) {
                    handle(packet);
                } else {
                    send(new Packet.ErrorResponse("Paquet invalide"));
                }
            }
        } catch (EOFException | SocketException e) {
            LOG.fine("Client déconnecté");
        } catch (SocketTimeoutException e) {
            LOG.info("Connexion fermée : délai d'authentification dépassé");
        } catch (IOException | ClassNotFoundException | RuntimeException e) {
            LOG.log(Level.WARNING, "Connexion interrompue", e);
        } finally {
            User current = user;
            if (current != null) {
                registry.unregister(current.getId(), this);
            }
        }
    }

    private void handle(Packet packet) throws IOException {
        try {
            if (user == null) {
                if (packet instanceof Packet.LoginRequest request) {
                    authenticate(auth.login(request.username(), request.password()));
                } else if (packet instanceof Packet.RegisterRequest request) {
                    authenticate(auth.register(request.username(), request.password()));
                } else {
                    send(new Packet.ErrorResponse("Authentification requise"));
                }
                return;
            }

            if (packet instanceof Packet.SendMessageRequest request) {
                Message saved = chat.send(user, request.receiverId(), request.content());
                send(new Packet.MessageEvent(saved));
            } else if (packet instanceof Packet.HistoryRequest request) {
                send(new Packet.HistoryResponse(new ArrayList<>(chat.history(user, request.otherUserId()))));
            } else if (packet instanceof Packet.UsersRequest) {
                send(new Packet.UsersResponse(new ArrayList<>(chat.users(user))));
            } else {
                send(new Packet.ErrorResponse("Requête non supportée"));
            }
        } catch (ValidationException | UsernameAlreadyExistsException e) {
            send(new Packet.ErrorResponse(e.getMessage()));
        } catch (DataAccessException e) {
            LOG.log(Level.SEVERE, "Erreur d'accès à la base de données", e);
            send(new Packet.ErrorResponse("Erreur interne du serveur"));
        }
    }

    private void authenticate(User authenticated) throws IOException {
        this.user = authenticated;
        registry.register(authenticated.getId(), this);
        socket.setSoTimeout(0);
        send(new Packet.AuthResponse(authenticated));
    }

    @Override
    public synchronized boolean send(Packet packet) {
        try {
            out.writeObject(packet);
            out.reset();
            out.flush();
            return true;
        } catch (IOException e) {
            close();
            return false;
        }
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // déjà fermé
        }
    }
}