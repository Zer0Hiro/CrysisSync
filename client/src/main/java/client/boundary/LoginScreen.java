package client.boundary;

import client.control.ClientListener;
import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * First screen (class_ecb): the user types a user name, password, server host and port.
 * Checks host and port, shows the problem in the error label, and passes valid input to
 * LoginClientController. User name and password are not checked yet (no LOGIN message
 * on the server before CS-21).
 */
public class LoginScreen extends VBox implements ClientListener {

    static final int MIN_PORT = 1;
    static final int MAX_PORT = 65535;

    private final LoginClientController controller;
    private final TextField usernameField = new TextField();
    private final PasswordField passwordField = new PasswordField();
    private final TextField hostField = new TextField();
    private final TextField portField = new TextField();
    private final Button loginButton = new Button("Log in");
    private final Label errorLabel = new Label();

    private Consumer<CrisisSyncClient> onLoggedIn;

    public LoginScreen(LoginClientController controller) {
        this.controller = controller;
        controller.addListener(this);

        setSpacing(16);
        setPadding(new Insets(24));
        setAlignment(Pos.CENTER);

        Label title = new Label("Log in to CrisisSync");
        title.getStyleClass().add("title-3");

        usernameField.setPromptText("Username");
        passwordField.setPromptText("Password");
        hostField.setPromptText("Server host or IP address");
        portField.setPromptText("Port");

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.setAlignment(Pos.CENTER);
        form.addRow(0, new Label("Username"), usernameField);
        form.addRow(1, new Label("Password"), passwordField);
        form.addRow(2, new Label("Host"), hostField);
        form.addRow(3, new Label("Port"), portField);

        errorLabel.getStyleClass().add("danger");
        errorLabel.setWrapText(true);
        clearError();

        loginButton.setDefaultButton(true);
        loginButton.setOnAction(e -> onLoginClicked());

        getChildren().addAll(title, form, errorLabel, loginButton);
    }

    public void onLoginClicked() {
        String host = hostField.getText();
        String port = portField.getText();
        Optional<String> error = firstError(host, port);
        if (error.isPresent()) {
            showLoginError(error.get());
            return;
        }
        clearError();
        setBusy(true);
        controller.login(usernameField.getText().strip(), passwordField.getText(), host.strip(), parsePort(port));
    }

    /** Called with the connection once logging in succeeds. */
    public void setOnLoggedIn(Consumer<CrisisSyncClient> onLoggedIn) {
        this.onLoggedIn = onLoggedIn;
    }

    public void showLoginError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    public void clearPassword() {
        passwordField.clear();
    }

    @Override
    public void onServerResponse(Object response) {
        if (response instanceof CrisisSyncClient client) {
            onFxThread(() -> {
                setBusy(false);
                clearPassword();
                if (onLoggedIn != null) {
                    onLoggedIn.accept(client);
                }
            });
        }
    }

    @Override
    public void showError(String message) {
        onFxThread(() -> {
            setBusy(false);
            showLoginError(message);
        });
    }

    /** While connecting: locks the form and shows "Connecting...". */
    void setBusy(boolean busy) {
        usernameField.setDisable(busy);
        passwordField.setDisable(busy);
        hostField.setDisable(busy);
        portField.setDisable(busy);
        loginButton.setDisable(busy);
        loginButton.setText(busy ? "Connecting..." : "Log in");
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private static void onFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    /** Returns an error message, or empty when the host is acceptable. */
    static Optional<String> hostError(String host) {
        if (host == null || host.isBlank()) {
            return Optional.of("Enter the server host or IP address.");
        }
        if (host.strip().chars().anyMatch(Character::isWhitespace)) {
            return Optional.of("The host cannot contain spaces.");
        }
        return Optional.empty();
    }

    /** Returns an error message, or empty when the port is a whole number from 1 to 65535. */
    static Optional<String> portError(String port) {
        String message = "Port must be a whole number from " + MIN_PORT + " to " + MAX_PORT + ".";
        if (port == null || port.isBlank()) {
            return Optional.of("Enter the server port.");
        }
        try {
            int value = Integer.parseInt(port.strip());
            return value >= MIN_PORT && value <= MAX_PORT ? Optional.empty() : Optional.of(message);
        } catch (NumberFormatException e) {
            return Optional.of(message);
        }
    }

    /** First problem found in host then port, or empty when both are fine. */
    static Optional<String> firstError(String host, String port) {
        return hostError(host).or(() -> portError(port));
    }

    /** The port as a number. Call only after portError returned empty. */
    static int parsePort(String port) {
        return Integer.parseInt(port.strip());
    }
}
