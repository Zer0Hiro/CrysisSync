package client.boundary;

import atlantafx.base.theme.PrimerLight;
import client.control.LoginClientController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * Client entry point. Opens LoginScreen; holds no business logic.
 */
public class ClientApp extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        // Layout from LoginScreen.fxml; FXMLLoader creates the screen class.
        FXMLLoader loader = new FXMLLoader(LoginScreen.class.getResource(LoginScreen.FXML));
        Scene scene = new Scene(loader.load());
        LoginScreen login = loader.getController();
        login.setController(new LoginClientController());

        stage.setTitle("CrisisSync");
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
