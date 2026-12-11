package server.boundary;

import atlantafx.base.theme.Styles;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import server.control.support.LogType;
import server.control.support.ServerMonitorListener;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Server monitor screen (Task 2, Part B.3): controller of ServerMonitorScreen.fxml.
 * The layout is in the FXML (edit it in Scene Builder); this class fills it:
 * live table of the connected clients (IP, host name, status) and the log of
 * every reservation/update request, which client got the lock and which were blocked.
 * Public methods are safe to call from any thread (OCSF runs on its own threads).
 */
public class ServerMonitorScreen implements ServerMonitorListener {

    /** FXML layout of this screen, next to this class on the classpath. */
    public static final String FXML = "ServerMonitorScreen.fxml";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ObservableList<ClientRow> clients = FXCollections.observableArrayList();
    private final ObservableList<LogEntry> log = FXCollections.observableArrayList();

    @FXML private Label serverAddress;
    @FXML private Label connectedCount;
    @FXML private TableView<ClientRow> clientTable;
    @FXML private TableColumn<ClientRow, String> ipCol;
    @FXML private TableColumn<ClientRow, String> hostCol;
    @FXML private TableColumn<ClientRow, String> statusCol;
    @FXML private ListView<LogEntry> logList;

    /** Called by FXMLLoader once the @FXML fields are set. */
    @FXML
    private void initialize() {
        clientTable.setItems(clients);
        ipCol.setCellValueFactory(c -> c.getValue().ip);
        hostCol.setCellValueFactory(c -> c.getValue().host);
        statusCol.setCellValueFactory(c -> c.getValue().status);
        statusCol.setCellFactory(col -> new StatusCell());

        logList.setItems(log);
        logList.setCellFactory(list -> new LogCell());

        refreshConnectedCount();
    }

    /**
     * Adds the client if it is new (matched by IP + host), otherwise updates its status.
     */
    @Override
    public void updateClientStatus(String host, String ip, String status) {
        runOnFx(() -> {
            ClientRow existing = null;
            for (ClientRow row : clients) {
                if (row.ip.get().equals(ip) && row.host.get().equals(host)) {
                    existing = row;
                    break;
                }
            }
            if (existing != null) {
                existing.status.set(status);
            } else {
                clients.add(new ClientRow(ip, host, status));
            }
            refreshConnectedCount();
        });
    }

    /**
     * Shows the address the clients type on their login screen.
     * Called by ServerApp once the server is listening.
     */
    public void showServerAddress(String ip, int port) {
        runOnFx(() -> serverAddress.setText("Listening on " + ip + ":" + port));
    }

    /** Appends one plain (INFO) line to the log. */
    @Override
    public void appendLog(String entry) {
        appendLog(LogType.INFO, entry);
    }

    /** Appends one line to the log, stamped with the current time. */
    @Override
    public void appendLog(LogType type, String entry) {
        LogEntry line = new LogEntry(LocalTime.now().format(TIME), type, entry);
        runOnFx(() -> {
            log.add(line);
            // after the next layout pass, so the new line is fully in view
            Platform.runLater(() -> logList.scrollTo(log.size() - 1));
        });
    }

    private void refreshConnectedCount() {
        long online = clients.stream().filter(c -> CONNECTED.equals(c.status.get())).count();
        connectedCount.setText(online + " / " + clients.size() + " clients connected");
    }

    /** AtlantaFX colour of a log tag (UI concern, so it lives here, not on LogType). */
    private static String styleOf(LogType type) {
        return switch (type) {
            case REQUEST -> Styles.ACCENT;
            case SELECT -> Styles.TEXT_SUBTLE;
            case UPDATE -> Styles.WARNING;
            case LOCK -> Styles.SUCCESS;
            case BLOCKED -> Styles.DANGER;
            case BROADCAST -> Styles.TEXT;
            case INFO -> Styles.TEXT_MUTED;
        };
    }

    private static void runOnFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }

    // --------------------------------------------------------------------- cells

    /** Status column: green CONNECTED / red DISCONNECTED, bold. */
    private static final class StatusCell extends TableCell<ClientRow, String> {
        private final Label badge = new Label();

        StatusCell() {
            badge.getStyleClass().add(Styles.TEXT_BOLD);
        }

        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            badge.getStyleClass().removeAll(Styles.SUCCESS, Styles.DANGER);
            if (empty || value == null) {
                setGraphic(null);
                return;
            }
            badge.setText(value);
            badge.getStyleClass().add(CONNECTED.equals(value) ? Styles.SUCCESS : Styles.DANGER);
            setGraphic(badge);
        }
    }

    /** Log line: muted time, coloured type tag, message. */
    private static final class LogCell extends ListCell<LogEntry> {
        private final Label time = new Label();
        private final Label tag = new Label();
        private final Label text = new Label();
        private final HBox box = new HBox(10, time, tag, text);

        LogCell() {
            Styles.addStyleClass(time, Styles.TEXT_MUTED, Styles.TEXT_SMALL);
            tag.getStyleClass().add(Styles.TEXT_BOLD);
            tag.setMinWidth(90); // fits the longest tag, BROADCAST
            box.setAlignment(Pos.CENTER_LEFT);
        }

        @Override
        protected void updateItem(LogEntry entry, boolean empty) {
            super.updateItem(entry, empty);
            for (LogType t : LogType.values()) {
                tag.getStyleClass().remove(styleOf(t));
            }
            if (empty || entry == null) {
                setGraphic(null);
                return;
            }
            time.setText(entry.time);
            tag.setText(entry.type.name());
            tag.getStyleClass().add(styleOf(entry.type));
            text.setText(entry.text);
            setGraphic(box);
        }
    }

    // --------------------------------------------------------------------- rows

    /** One row of the clients table. Properties so the table refreshes on change. */
    private static final class ClientRow {
        final StringProperty ip;
        final StringProperty host;
        final StringProperty status;

        ClientRow(String ip, String host, String status) {
            this.ip = new SimpleStringProperty(ip);
            this.host = new SimpleStringProperty(host);
            this.status = new SimpleStringProperty(status);
        }
    }

    private record LogEntry(String time, LogType type, String text) {
    }
}
