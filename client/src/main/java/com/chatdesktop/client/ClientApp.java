package com.chatdesktop.client;

import com.chatdesktop.client.net.ServerConnection;
import com.chatdesktop.common.protocol.Packet;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import com.chatdesktop.client.ui.ChatView;

import java.io.IOException;

public class ClientApp extends Application {
    private Stage stage;
    private static final String HOST = System.getenv().getOrDefault("SERVER_HOST", "127.0.0.1");
    private static final int PORT = Integer.parseInt(System.getenv().getOrDefault("SERVER_PORT", "9000"));

    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final Button loginButton = new Button("Se connecter");
    private final Button registerButton = new Button("S'inscrire");
    private final Label statusLabel = new Label();

    private ServerConnection connection;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        usernameField.setPromptText("Nom d'utilisateur");
        passwordField.setPromptText("Mot de passe");
        statusLabel.setWrapText(true);

        loginButton.setDefaultButton(true);
        loginButton.setOnAction(e -> submit(false));
        registerButton.setOnAction(e -> submit(true));

        Label title = new Label("Chat Desktop");
        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        HBox buttons = new HBox(10, loginButton, registerButton);
        buttons.setAlignment(Pos.CENTER);

        VBox root = new VBox(12, title, usernameField, passwordField, buttons, statusLabel);
        root.setPadding(new Insets(30));
        root.setAlignment(Pos.CENTER);

        stage.setTitle("Chat Desktop - Connexion");
        stage.setScene(new Scene(root, 360, 320));
        stage.show();

    }

    private void submit(boolean register) {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        if (username.isEmpty() || password.isEmpty()) {
            showError("Renseignez le nom d'utilisateur et le mot de passe");
            return;
        }
        setBusy(true);
        statusLabel.setText("");

        new Thread(() -> {
            try {
                if (connection == null) {
                    connection = new ServerConnection(HOST, PORT);
                }
                connection.setListener(packet -> Platform.runLater(() -> onPacket(packet)));
                connection.send(register
                        ? new Packet.RegisterRequest(username, password)
                        : new Packet.LoginRequest(username, password));
            } catch (IOException e) {
                connection = null;
                Platform.runLater(() -> showError("Serveur injoignable"));
            }
        }, "auth-request").start();
    }

    private void onPacket(Packet packet) {
        setBusy(false);
        if (packet instanceof Packet.AuthResponse response) {
            ChatView chat = new ChatView(connection, response.user());
            stage.setTitle("Chat Desktop - " + response.user().getUsername());
            stage.setScene(new Scene(chat.getRoot(), 900, 600));
            stage.centerOnScreen();
        } else if (packet instanceof Packet.ErrorResponse error) {
            showError(error.message());
        }
    }

    private void showError(String message) {
        setBusy(false);
        statusLabel.setStyle("-fx-text-fill: red;");
        statusLabel.setText(message);
    }

    private void setBusy(boolean busy) {
        loginButton.setDisable(busy);
        registerButton.setDisable(busy);
    }

    @Override
    public void stop() {
        if (connection != null) {
            connection.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}