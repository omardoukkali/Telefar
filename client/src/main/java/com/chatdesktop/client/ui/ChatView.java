package com.chatdesktop.client.ui;

import com.chatdesktop.client.net.ServerConnection;
import com.chatdesktop.common.model.Message;
import com.chatdesktop.common.model.MessageStatus;
import com.chatdesktop.common.model.User;
import com.chatdesktop.common.protocol.Packet;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ChatView {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final ServerConnection connection;
    private final User me;
    private final ExecutorService sender = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "chat-sender");
        thread.setDaemon(true);
        return thread;
    });

    private final ObservableList<User> contacts = FXCollections.observableArrayList();
    private final ObservableList<Message> messages = FXCollections.observableArrayList();
    private final Map<Long, Integer> unread = new HashMap<>();

    private final ListView<User> contactList = new ListView<>(contacts);
    private final ListView<Message> messageList = new ListView<>(messages);
    private final Label conversationTitle = new Label("Sélectionnez un contact");
    private final Label statusLabel = new Label();
    private final TextField input = new TextField();
    private final Button sendButton = new Button("Envoyer");
    private final BorderPane root = new BorderPane();

    private User selected;
    private boolean connectionLost;

    public ChatView(ServerConnection connection, User me) {
        this.connection = connection;
        this.me = me;
        buildUi();
        connection.setListener(packet -> Platform.runLater(() -> onPacket(packet)));
        connection.setOnClosed(() -> Platform.runLater(this::onConnectionLost));
        send(new Packet.UsersRequest());
    }

    public Parent getRoot() {
        return root;
    }

    // ---------- Interface ----------

    private void buildUi() {
        Label meLabel = new Label("Connecté : " + me.getUsername());
        meLabel.setStyle("-fx-font-weight: bold;");

        Button refresh = new Button("Actualiser les contacts");
        refresh.setMaxWidth(Double.MAX_VALUE);
        refresh.setOnAction(e -> send(new Packet.UsersRequest()));

        contactList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(User user, boolean empty) {
                super.updateItem(user, empty);
                if (empty || user == null) {
                    setText(null);
                    setStyle("");
                    return;
                }
                int count = unread.getOrDefault(user.getId(), 0);
                setText(count > 0 ? user.getUsername() + "  (" + count + ")" : user.getUsername());
                setStyle(count > 0 ? "-fx-font-weight: bold;" : "");
            }
        });
        contactList.getSelectionModel().selectedItemProperty().addListener((obs, old, user) -> {
            if (user != null) {
                selectContact(user);
            }
        });

        messageList.setStyle("-fx-background-color: #efeae2;");
        messageList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(Message message, boolean empty) {
                super.updateItem(message, empty);
                if (empty || message == null) {
                    setGraphic(null);
                    setText(null);
                    setStyle("");
                    return;
                }
                boolean mine = message.getSenderId() == me.getId();

                Label text = new Label(message.getContent());
                text.setWrapText(true);
                text.setMaxWidth(380);

                String meta = TIME.format(message.getSentAt()) + (mine ? "  " + tick(message.getStatus()) : "");
                Label time = new Label(meta);
                time.setStyle("-fx-font-size: 10px; -fx-text-fill: #667781;");

                VBox bubble = new VBox(2, text, time);
                bubble.setPadding(new Insets(6, 10, 6, 10));
                bubble.setStyle("-fx-background-radius: 10; -fx-background-color: "
                        + (mine ? "#d9fdd3" : "#ffffff") + ";");

                HBox row = new HBox(bubble);
                row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
                row.prefWidthProperty().bind(messageList.widthProperty().subtract(35));

                setGraphic(row);
                setText(null);
                setStyle("-fx-background-color: transparent;");
            }
        });

        VBox left = new VBox(8, meLabel, refresh, contactList);
        left.setPadding(new Insets(10));
        left.setPrefWidth(240);
        VBox.setVgrow(contactList, Priority.ALWAYS);

        conversationTitle.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        VBox header = new VBox(2, conversationTitle, statusLabel);
        header.setPadding(new Insets(10));

        input.setPromptText("Écrire un message");
        input.setOnAction(e -> sendMessage());
        sendButton.setOnAction(e -> sendMessage());
        HBox.setHgrow(input, Priority.ALWAYS);
        HBox bottom = new HBox(8, input, sendButton);
        bottom.setPadding(new Insets(10));

        BorderPane center = new BorderPane();
        center.setTop(header);
        center.setCenter(messageList);
        center.setBottom(bottom);

        root.setLeft(left);
        root.setCenter(center);
        setInputEnabled(false);
    }

    private static String tick(MessageStatus status) {
        return status == MessageStatus.SENT ? "✓" : "✓✓";
    }

    private void setInputEnabled(boolean enabled) {
        boolean allowed = enabled && !connectionLost;
        input.setDisable(!allowed);
        sendButton.setDisable(!allowed);
    }

    private void showStatus(String text) {
        statusLabel.setStyle("-fx-text-fill: red;");
        statusLabel.setText(text);
    }

    private void scrollToEnd() {
        Platform.runLater(() -> messageList.scrollTo(messages.size() - 1));
    }

    // ---------- Actions ----------

    private void selectContact(User user) {
        if (selected != null && selected.getId() == user.getId()) {
            return;
        }
        selected = user;
        unread.remove(user.getId());
        contactList.refresh();
        conversationTitle.setText(user.getUsername());
        statusLabel.setText("");
        messages.clear();
        setInputEnabled(true);
        send(new Packet.HistoryRequest(user.getId()));
    }

    private void sendMessage() {
        String text = input.getText().trim();
        if (selected == null || text.isEmpty()) {
            return;
        }
        send(new Packet.SendMessageRequest(selected.getId(), text));
        input.clear();
    }

    private void send(Packet packet) {
        sender.execute(() -> {
            try {
                connection.send(packet);
            } catch (IOException e) {
                Platform.runLater(this::onConnectionLost);
            }
        });
    }

    // ---------- Réception ----------

    private void onPacket(Packet packet) {
        if (packet instanceof Packet.UsersResponse response) {
            long selectedId = selected == null ? -1 : selected.getId();
            contacts.setAll(response.users());
            contacts.stream()
                    .filter(u -> u.getId() == selectedId)
                    .findFirst()
                    .ifPresent(u -> contactList.getSelectionModel().select(u));
        } else if (packet instanceof Packet.HistoryResponse response) {
            if (selected != null) {
                long selectedId = selected.getId();
                messages.setAll(response.messages().stream()
                        .filter(m -> otherParty(m) == selectedId)
                        .toList());
                scrollToEnd();
            }
        } else if (packet instanceof Packet.MessageEvent event) {
            onMessage(event.message());
        } else if (packet instanceof Packet.ErrorResponse error) {
            showStatus(error.message());
        }
    }

    private void onMessage(Message message) {
        long other = otherParty(message);

        if (selected != null && selected.getId() == other) {
            boolean alreadyShown = messages.stream().anyMatch(m -> m.getId() == message.getId());
            if (!alreadyShown) {
                messages.add(message);
                scrollToEnd();
            }
            return;
        }

        if (message.getSenderId() != me.getId()) {
            unread.merge(other, 1, Integer::sum);
            contactList.refresh();
            boolean knownContact = contacts.stream().anyMatch(u -> u.getId() == other);
            if (!knownContact) {
                send(new Packet.UsersRequest());
            }
        }
    }

    private long otherParty(Message message) {
        return message.getSenderId() == me.getId() ? message.getReceiverId() : message.getSenderId();
    }

    private void onConnectionLost() {
        connectionLost = true;
        setInputEnabled(false);
        showStatus("Connexion au serveur perdue");
    }
}