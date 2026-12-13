package client.boundary;

import client.control.ClientListener;
import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * First screen (class_ecb): controller of LoginScreen.fxml. The layout is in the FXML (edit it
 * in Scene Builder). The user types the server host and port (Task2 B.1).
 * Checks them, shows the problem in the error label, and passes valid input to
 * LoginClientController. User name and password come back with CS-33; class_ecb shows
 * that final version.
 */
public class LoginScreen implements ClientListener {

    /** FXML layout of this screen, next to this class on the classpath. */
    public static final String FXML = "LoginScreen.fxml";

    static final int MIN_PORT = 1;
    static final int MAX_PORT = 65535;

    @FXML private TextField hostField;
    @FXML private TextField portField;
    @FXML private Button loginButton;
    @FXML private Label errorLabel;

    private LoginClientController controller;
    private Consumer<CrisisSyncClient> onLoggedIn;

    /** Connects the screen to its control class. Call once, after loading the FXML. */
    public void setController(LoginClientController controller) {
        this.controller = controller;
        controller.addListener(this);
    }

    @FXML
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
        controller.login(host.strip(), parsePort(port));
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

    @Override
    public void onServerResponse(Object response) {
        if (response instanceof CrisisSyncClient client) {
            onFxThread(() -> {
                setBusy(false);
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
