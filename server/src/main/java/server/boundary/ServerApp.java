package server.boundary;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Server entry point. Starts CrisisSyncServer and opens ServerMonitorScreen;
 * holds no business logic.
 */
public class ServerApp extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("CrisisSync Server");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
