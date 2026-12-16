package server;

import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import server.boundary.ServerMonitorScreen;
import server.control.CrisisSyncServer;
import server.control.resource.ResourcePoolController;
import server.control.support.AuditLogController;
import server.control.support.LogType;
import server.control.support.NotificationController;
import server.dao.DBConnector;
import server.dao.ResourceDAO;

import java.io.IOException;
import java.io.Reader;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Server entry point. Opens ServerMonitorScreen, then builds and starts
 * CrisisSyncServer with its controllers (see startServer); holds no business logic.
 */
public class ServerApp extends Application {

    /** The running server, closed when the window closes; null if it did not start. */
    private CrisisSyncServer server;

    @Override
    public void start(Stage stage) throws IOException {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        // Layout from ServerMonitorScreen.fxml; FXMLLoader creates the controller.
        FXMLLoader loader = new FXMLLoader(ServerMonitorScreen.class.getResource(ServerMonitorScreen.FXML));
        Parent root = loader.load();
        ServerMonitorScreen monitor = loader.getController();

        stage.setTitle("CrisisSync Server");
        Scene scene = new Scene(root);
        stage.setScene(scene);
        stage.show();

        // Don't let the window shrink below the layout's minimum (the FXML minHeights),
        // so the log never collapses to just its scrollbar.
        stage.setMinWidth(stage.getWidth() - scene.getWidth() + root.minWidth(-1));
        stage.setMinHeight(stage.getHeight() - scene.getHeight() + root.minHeight(-1));

        startServer(monitor);
    }

    /**
     * Composition root: builds the DAO, the controllers and the server, and wires
     * them together. The control classes create none of their collaborators.
     * Problems are shown in the monitor's log instead of crashing the window.
     */
    private void startServer(ServerMonitorScreen monitor) {
        ServerConfig config;
        try {
            config = loadConfig();
        } catch (IOException | IllegalArgumentException e) {
            monitor.appendLog(LogType.INFO, "Server not started: " + e.getMessage());
            return;
        }

        DBConnector connector = new DBConnector(config.dbUrl(), config.dbUser(), config.dbPassword());
        try (Connection connection = connector.openConnection()) {
            monitor.appendLog(LogType.INFO, "Connected to MySQL: " + connection.getCatalog()
                    + " (" + config.dbUrl() + ")");
        } catch (SQLException e) {
            monitor.appendLog(LogType.INFO, "Server not started, cannot connect to MySQL: " + e.getMessage());
            return;
        }

        CrisisSyncServer crisisServer = new CrisisSyncServer(config.port(), monitor);
        AuditLogController auditLog = new AuditLogController(monitor);
        NotificationController notifications = new NotificationController(crisisServer);
        ResourcePoolController resourcePool =
                new ResourcePoolController(new ResourceDAO(connector), auditLog, notifications);
        crisisServer.setResourcePoolController(resourcePool);

        try {
            crisisServer.listen();
        } catch (IOException e) {
            monitor.appendLog(LogType.INFO, "Server not started, cannot listen on port "
                    + config.port() + ": " + e.getMessage());
            return;
        }
        server = crisisServer;
        monitor.showServerAddress(localAddress(), config.port());
    }

    private static ServerConfig loadConfig() throws IOException {
        Path file = Path.of(ServerConfig.FILE_NAME);
        if (!Files.exists(file)) {
            throw new IOException(ServerConfig.FILE_NAME + " not found; copy server/db.properties.example to "
                    + file.toAbsolutePath());
        }
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            props.load(reader);
        }
        return ServerConfig.from(props);
    }

    private static String localAddress() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException e) {
            return "localhost";
        }
    }

    @Override
    public void stop() throws IOException {
        if (server != null) {
            server.close();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
