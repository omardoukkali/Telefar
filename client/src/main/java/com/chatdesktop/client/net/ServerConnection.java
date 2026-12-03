package com.chatdesktop.client.net;

import com.chatdesktop.common.protocol.Packet;
import com.chatdesktop.common.protocol.SerializationFilters;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.function.Consumer;

public class ServerConnection implements AutoCloseable {

    private final Socket socket = new Socket();
    private final ObjectOutputStream out;
    private final ObjectInputStream in;
    private volatile Consumer<Packet> listener = packet -> { };
    private volatile Runnable onClosed = () -> { };

    public ServerConnection(String host, int port) throws IOException {
        socket.connect(new InetSocketAddress(host, port), 5000);
        out = new ObjectOutputStream(socket.getOutputStream());
        out.flush();
        in = new ObjectInputStream(socket.getInputStream());
        in.setObjectInputFilter(SerializationFilters.PROTOCOL);

        Thread reader = new Thread(this::readLoop, "server-reader");
        reader.setDaemon(true);
        reader.start();
    }

    public void setListener(Consumer<Packet> listener) {
        this.listener = listener;
    }

    public void setOnClosed(Runnable onClosed) {
        this.onClosed = onClosed;
    }

    public synchronized void send(Packet packet) throws IOException {
        out.writeObject(packet);
        out.reset();
        out.flush();
    }

    private void readLoop() {
        try {
            while (!socket.isClosed()) {
                Object received = in.readObject();
                if (received instanceof Packet packet) {
                    listener.accept(packet);
                }
            }
        } catch (IOException | ClassNotFoundException e) {
            // connexion perdue ou fermée
        } finally {
            onClosed.run();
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