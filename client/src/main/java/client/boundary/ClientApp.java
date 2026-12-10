package client.boundary;

import atlantafx.base.theme.PrimerLight;
import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import client.control.ResourcePoolClientController;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

/**
 * Client entry point. Opens LoginScreen, then ResourcePoolScreen once connected;
 * holds no business logic.
 */
public class ClientApp extends Application {

    private CrisisSyncClient client;

    @Override
    public void start(Stage stage) {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
        LoginScreen login = new LoginScreen(new LoginClientController());
        login.setOnLoggedIn(connected -> {
            client = connected;
            showResourcePool(stage);
        });
        stage.setTitle("CrisisSync");
        stage.setScene(new Scene(login, 420, 380));
        stage.show();
    }

    @Override
    public void stop() {
        if (client != null) {
            client.disconnect();
        }
    }

    private void showResourcePool(Stage stage) {
        stage.setScene(new Scene(new ResourcePoolScreen(new ResourcePoolClientController()), 860, 420));
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
