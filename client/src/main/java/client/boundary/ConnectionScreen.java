package client.boundary;

import client.control.ConnectionInput;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import java.util.function.BiConsumer;




/**
 * First screen: the user types the server host and port, then presses Connect.
 * Checks the input and shows the problem in the error label. It does not connect;
 * a valid host and port are handed to the handler set with setOnConnect.
 */
public class ConnectionScreen extends VBox {

    private final TextField hostField = new TextField();
    private final TextField portField = new TextField();
    private final Button connectButton = new Button("Connect");
    private final Label errorLabel = new Label();

    private BiConsumer<String, Integer> onConnect;

    public ConnectionScreen() {
        setSpacing(16);
        setPadding(new Insets(24));
        setAlignment(Pos.CENTER);

        Label title = new Label("Connect to CrisisSync server");
        title.getStyleClass().add("title-3");

        hostField.setPromptText("Server host or IP address");
        portField.setPromptText("Port");

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.setAlignment(Pos.CENTER);
        form.addRow(0, new Label("Host"), hostField);
        form.addRow(1, new Label("Port"), portField);

        errorLabel.getStyleClass().add("danger");
        errorLabel.setWrapText(true);
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        connectButton.setDefaultButton(true);
        connectButton.setOnAction(e -> submit());

        getChildren().addAll(title, form, errorLabel, connectButton);
    }

    /** Called with the host and port once both pass the input checks. */
    public void setOnConnect(BiConsumer<String, Integer> onConnect) {
        this.onConnect = onConnect;
    }

    /** Shows a message under the form. Used for input errors now, connection errors later. */
    public void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    public void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    /** While a connection is being made: locks the form and shows "Connecting...". */
    public void setBusy(boolean busy) {
        hostField.setDisable(busy);
        portField.setDisable(busy);
        connectButton.setDisable(busy);
        connectButton.setText(busy ? "Connecting..." : "Connect");
    }

    private void submit() {
        String host = hostField.getText();
        String port = portField.getText();
        var error = ConnectionInput.firstError(host, port);
        if (error.isPresent()) {
            showError(error.get());
            return;
        }
        clearError();
        if (onConnect != null) {
            onConnect.accept(host.strip(), ConnectionInput.parsePort(port));
        }
    }
}
