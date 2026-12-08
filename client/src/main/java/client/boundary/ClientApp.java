package client.boundary;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Client entry point. Opens LoginScreen; holds no business logic.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("CrisisSync");
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
