package client;

import atlantafx.base.theme.PrimerLight;
import client.boundary.LoginScreen;
import client.boundary.ResourcePoolScreen;
import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import client.control.ResourcePoolClientController;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.UncheckedIOException;

/**
 * Client entry point. Opens LoginScreen, then ResourcePoolScreen once connected;
 * holds no business logic.
 */
public class ClientApp extends Application {

    private CrisisSyncClient client;

    @Override
    public void start(Stage stage) {
        setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        FXMLLoader loader = load(LoginScreen.class, LoginScreen.FXML);
        LoginScreen login = loader.getController();
        login.setController(new LoginClientController());
        login.setOnLoggedIn(connected -> {
            client = connected;
            showResourcePool(stage);
        });

        stage.setTitle("CrisisSync");
        stage.setScene(new Scene(loader.getRoot()));
        stage.show();
    }

    @Override
    public void stop() {
        if (client != null) {
            client.disconnect();
        }
    }

    private void showResourcePool(Stage stage) {
        FXMLLoader loader = load(ResourcePoolScreen.class, ResourcePoolScreen.FXML);
        ResourcePoolScreen pool = loader.getController();
        pool.setController(new ResourcePoolClientController(client));

        stage.setScene(new Scene(loader.getRoot()));
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    /** Loads a screen's FXML layout. The loader then holds the layout and its screen class. */
    private static FXMLLoader load(Class<?> screen, String fxml) {
        FXMLLoader loader = new FXMLLoader(screen.getResource(fxml));
        try {
            loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load " + fxml, e);
        }
        return loader;
    }

    public static void main(String[] args) {
        launch(args);
    }
}
