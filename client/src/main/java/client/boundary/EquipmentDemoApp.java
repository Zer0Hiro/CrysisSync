package client.boundary;

import atlantafx.base.theme.PrimerLight;
import client.control.FakeEquipmentService;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Temporary launcher: shows EquipmentScreen on fake rows so it can be tried without a server.
 * Remove once the connection screen opens the equipment screen after connecting.
 */
public class EquipmentDemoApp extends Application {

    @Override
    public void start(Stage stage) {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        stage.setTitle("CrisisSync - Equipment (demo data)");
        stage.setScene(new Scene(new EquipmentScreen(new FakeEquipmentService()), 820, 420));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
