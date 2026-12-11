package server.boundary;

import atlantafx.base.theme.PrimerLight;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import server.control.support.LogType;
import server.control.support.ServerMonitorListener.ClientStatus;

import java.io.IOException;

/**
 * Server entry point. Starts CrisisSyncServer and opens ServerMonitorScreen;
 * holds no business logic.
 */
public class ServerApp extends Application {

    @Override
    public void start(Stage stage) throws IOException {
        Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());

        // Layout from ServerMonitorScreen.fxml; FXMLLoader creates the controller.
        FXMLLoader loader = new FXMLLoader(ServerMonitorScreen.class.getResource(ServerMonitorScreen.FXML));
        Parent root = loader.load();
        ServerMonitorScreen monitor = loader.getController();

        // TODO (CS-22): start CrisisSyncServer here and register `monitor` as its
        //  ServerMonitorListener, then delete loadDummyData().
        loadDummyData(monitor);

        stage.setTitle("CrisisSync Server");
        Scene scene = new Scene(root);
        stage.setScene(scene);
        stage.show();

        // Don't let the window shrink below the layout's minimum (the FXML minHeights),
        // so the log never collapses to just its scrollbar.
        stage.setMinWidth(stage.getWidth() - scene.getWidth() + root.minWidth(-1));
        stage.setMinHeight(stage.getHeight() - scene.getHeight() + root.minHeight(-1));
    }

    // ---------------------------------------------------------------------
    // DUMMY DATA - for the UI only (CS-63). NOT real clients or requests.
    // Remove once the real server feeds the screen.
    // ---------------------------------------------------------------------
    // Follows the live test of Task 2, Part B.4 (4 computers, Equipment 101-105).
    private static void loadDummyData(ServerMonitorScreen monitor) {
        // Dummy: server address (real one comes from the started server)
        monitor.showServerAddress("192.168.1.10", 5555);
        monitor.appendLog(LogType.INFO, "Connected to MySQL schema crisissync_proto");
        monitor.appendLog(LogType.INFO, "Server listening on port 5555");

        // Dummy step 1: 3 clients connect; one drops and reconnects.
        // OCSF+ gives the reconnect a new id (CLIENT-4); the screen reuses its old row.
        monitor.updateClientStatus("CLIENT-1", "192.168.1.11", "dispatch-pc-1", ClientStatus.CONNECTED);
        monitor.updateClientStatus("CLIENT-2", "192.168.1.12", "dispatch-pc-2", ClientStatus.CONNECTED);
        monitor.updateClientStatus("CLIENT-3", "192.168.1.13", "logistics-pc-3", ClientStatus.CONNECTED);
        monitor.appendLog(LogType.INFO, "CLIENT-1 dispatch-pc-1 (192.168.1.11) connected");
        monitor.appendLog(LogType.INFO, "CLIENT-2 dispatch-pc-2 (192.168.1.12) connected");
        monitor.appendLog(LogType.INFO, "CLIENT-3 logistics-pc-3 (192.168.1.13) connected");
        monitor.updateClientStatus("CLIENT-3", "192.168.1.13", "logistics-pc-3", ClientStatus.DISCONNECTED);
        monitor.appendLog(LogType.INFO, "CLIENT-3 logistics-pc-3 (192.168.1.13) disconnected");
        monitor.updateClientStatus("CLIENT-4", "192.168.1.13", "logistics-pc-3", ClientStatus.CONNECTED);
        monitor.appendLog(LogType.INFO, "CLIENT-4 logistics-pc-3 (192.168.1.13) reconnected");

        // Dummy step 2 (READ): a client loads the equipment table
        monitor.appendLog(LogType.REQUEST, "dispatch-pc-1: load equipment");
        monitor.appendLog(LogType.SELECT, "SELECT * FROM Equipment -> 5 rows to dispatch-pc-1");

        // Dummy step 3 (WRITE): a client updates an item; the other clients refresh
        monitor.appendLog(LogType.REQUEST, "logistics-pc-3: update 103 (Bulldozer) to Available, station 1");
        monitor.appendLog(LogType.UPDATE, "UPDATE Equipment 103: status=Available, station=1 -> 1 row, committed");
        monitor.appendLog(LogType.BROADCAST, "Equipment 103 sent to 3 clients");

        // Dummy step 4 (race): all 3 clients reserve 101 at the same moment
        monitor.appendLog(LogType.REQUEST, "dispatch-pc-1: reserve 101 (Ambulance) for station 2");
        monitor.appendLog(LogType.REQUEST, "dispatch-pc-2: reserve 101 (Ambulance) for station 3");
        monitor.appendLog(LogType.REQUEST, "logistics-pc-3: reserve 101 (Ambulance) for station 4");
        monitor.appendLog(LogType.LOCK, "101: dispatch-pc-2 won the lock (SELECT ... FOR UPDATE)");
        monitor.appendLog(LogType.UPDATE, "UPDATE Equipment 101: status=Reserved, station=3 -> 1 row, committed");
        monitor.appendLog(LogType.BLOCKED, "101: dispatch-pc-1 blocked, already Reserved -> conflict, rolled back");
        monitor.appendLog(LogType.BLOCKED, "101: logistics-pc-3 blocked, already Reserved -> conflict, rolled back");
        monitor.appendLog(LogType.BROADCAST, "Equipment 101 sent to 3 clients");

        // Dummy: a client closes, so both statuses show in the table
        monitor.updateClientStatus("CLIENT-4", "192.168.1.13", "logistics-pc-3", ClientStatus.DISCONNECTED);
        monitor.appendLog(LogType.INFO, "CLIENT-4 logistics-pc-3 (192.168.1.13) disconnected");
    }
    // ----------------------------- END DUMMY DATA -------------------------

    public static void main(String[] args) {
        launch(args);
    }
}
