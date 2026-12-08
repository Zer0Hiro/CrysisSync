package client.boundary;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Client entry point. Opens LoginScreen; holds no business logic.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage stage) {
        stage.setTitle("CrisisSync");
        stage.setScene(new Scene(new StackPane(new Label("Client")), 400, 300));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
