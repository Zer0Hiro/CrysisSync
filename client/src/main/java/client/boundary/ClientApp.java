package client.boundary;

import atlantafx.base.theme.PrimerLight;
import client.control.ConnectionController;
import client.control.FakeEquipmentService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;
import ocsf.ocsfplus.client.EnhancedClient;

/**
 * Client entry point. Opens ConnectionScreen; on a successful connect shows EquipmentScreen.
 * Holds no business logic.
 */
public class ClientApp extends Application {

    private final ConnectionController connection = new ConnectionController();
    private EnhancedClient client;

    @Override
    public void start(Stage stage) {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        ConnectionScreen screen = new ConnectionScreen();
        screen.setOnConnect((host, port) -> connect(stage, screen, host, port));
        stage.setTitle("CrisisSync");
        stage.setScene(new Scene(screen, 420, 320));
        stage.show();
    }

    @Override
    public void stop() {
        if (client != null) {
            client.disconnect();
        }
    }

    private void connect(Stage stage, ConnectionScreen screen, String host, int port) {
        screen.clearError();
        screen.setBusy(true);
        connection.connect(host, port).whenComplete((connected, error) -> Platform.runLater(() -> {
            screen.setBusy(false);
            if (error != null) {
                screen.showError(ConnectionController.errorMessage(error));
                return;
            }
            client = connected;
            showEquipment(stage);
        }));
    }

    // The fake rows are replaced by the real server calls in CS-69.
    private void showEquipment(Stage stage) {
        stage.setScene(new Scene(new EquipmentScreen(new FakeEquipmentService()), 820, 420));
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
