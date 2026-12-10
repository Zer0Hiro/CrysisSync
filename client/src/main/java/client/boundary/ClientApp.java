package client.boundary;

import atlantafx.base.theme.PrimerLight;
import client.control.LoginClientController;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Client entry point. Opens LoginScreen; holds no business logic.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage stage) {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        stage.setTitle("CrisisSync");
        stage.setScene(new Scene(new LoginScreen(new LoginClientController()), 420, 380));
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
