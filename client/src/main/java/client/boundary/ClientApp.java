package client.boundary;

import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Client entry point. Opens ConnectionScreen; holds no business logic.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage stage) {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        stage.setTitle("CrisisSync");
        stage.setScene(new Scene(new ConnectionScreen(), 420, 320));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
