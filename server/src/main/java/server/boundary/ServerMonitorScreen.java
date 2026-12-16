package server.boundary;

import atlantafx.base.theme.Styles;
import common.FxThread;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.text.Text;
import server.control.support.LogType;
import server.control.support.ServerMonitorListener;
import server.control.support.ServerMonitorListener.ClientStatus;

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
    @FXML private TableColumn<ClientRow, String> idCol;
    @FXML private TableColumn<ClientRow, String> ipCol;
    @FXML private TableColumn<ClientRow, String> hostCol;
    @FXML private TableColumn<ClientRow, ClientStatus> statusCol;
    @FXML private TableView<LogEntry> logTable;
    @FXML private TableColumn<LogEntry, String> timeCol;
    @FXML private TableColumn<LogEntry, LogType> typeCol;
    @FXML private TableColumn<LogEntry, String> messageCol;

    /** Called by FXMLLoader once the @FXML fields are set. */
    @FXML
    private void initialize() {
        clientTable.setItems(clients);
        idCol.setCellValueFactory(c -> c.getValue().clientId);
        ipCol.setCellValueFactory(c -> c.getValue().ip);
        hostCol.setCellValueFactory(c -> c.getValue().host);
        statusCol.setCellValueFactory(c -> c.getValue().status);
        statusCol.setCellFactory(col -> new StatusCell());

        logTable.setItems(log);
        timeCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().time()));
        timeCol.getStyleClass().add(Styles.TEXT_MUTED);
        typeCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().type()));
        typeCol.setCellFactory(col -> new TypeCell());
        messageCol.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().text()));
        messageCol.setCellFactory(col -> new WrappingCell());

        refreshConnectedCount();
    }

    /**
     * Adds or updates the client's row. Rows are matched by OCSF+ client id, so
     * several clients on one PC get separate rows. A reconnecting client gets a
     * new id from OCSF+, so on CONNECTED a DISCONNECTED row from the same IP and
     * host is taken over instead of adding a second row for the same client.
     */
    @Override
    public void updateClientStatus(String clientId, String ip, String host, ClientStatus status) {
        FxThread.run(() -> {
            ClientRow row = findById(clientId);
            if (row == null && status == ClientStatus.CONNECTED) {
                row = findDisconnected(ip, host);
            }
            if (row != null) {
                row.clientId.set(clientId);
                row.status.set(status);
            } else {
                clients.add(new ClientRow(clientId, ip, host, status));
            }
            refreshConnectedCount();
        });
    }

    private ClientRow findById(String clientId) {
        for (ClientRow row : clients) {
            if (row.clientId.get().equals(clientId)) {
                return row;
            }
        }
        return null;
    }

    private ClientRow findDisconnected(String ip, String host) {
        for (ClientRow row : clients) {
            if (row.status.get() == ClientStatus.DISCONNECTED
                    && row.ip.get().equals(ip) && row.host.get().equals(host)) {
                return row;
            }
        }
        return null;
    }

    /**
     * Shows the address the clients type on their login screen.
     * Called by ServerApp once the server is listening.
     */
    public void showServerAddress(String ip, int port) {
        FxThread.run(() -> serverAddress.setText("Listening on " + ip + ":" + port));
    }

    /** Appends one plain (INFO) line to the log. */
    @Override
    public void appendLog(String entry) {
        appendLog(LogType.INFO, entry);
    }

    /** Appends one line to the log, stamped with the current time. */
    @Override
    public void appendLog(LogType type, String entry) {
        // Time taken here, when the event happens, not when the JavaFX thread gets to it.
        LogEntry line = new LogEntry(LocalTime.now().format(TIME), type, entry);
        FxThread.run(() -> {
            log.add(line);
            // after the next layout pass, so the new line is fully in view
            Platform.runLater(() -> logTable.scrollTo(log.size() - 1));
        });
    }

    private void refreshConnectedCount() {
        long online = clients.stream().filter(c -> c.status.get() == ClientStatus.CONNECTED).count();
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

    // --------------------------------------------------------------------- cells

    /** Status column: green CONNECTED / red DISCONNECTED, bold. */
    private static final class StatusCell extends TableCell<ClientRow, ClientStatus> {
        private final Label badge = new Label();

        StatusCell() {
            badge.getStyleClass().add(Styles.TEXT_BOLD);
        }

        @Override
        protected void updateItem(ClientStatus value, boolean empty) {
            super.updateItem(value, empty);
            // JavaFX reuses cells for other rows, so the previous row's colour is removed first.
            badge.getStyleClass().removeAll(Styles.SUCCESS, Styles.DANGER);
            if (empty || value == null) {
                setGraphic(null);
                return;
            }
            badge.setText(value.name());
            badge.getStyleClass().add(value == ClientStatus.CONNECTED ? Styles.SUCCESS : Styles.DANGER);
            setGraphic(badge);
        }
    }

    /** Log type column: bold tag in the type's colour. */
    private static final class TypeCell extends TableCell<LogEntry, LogType> {
        private final Label tag = new Label();

        TypeCell() {
            tag.getStyleClass().add(Styles.TEXT_BOLD);
        }

        @Override
        protected void updateItem(LogType type, boolean empty) {
            super.updateItem(type, empty);
            for (LogType t : LogType.values()) {
                tag.getStyleClass().remove(styleOf(t));
            }
            if (empty || type == null) {
                setGraphic(null);
                return;
            }
            tag.setText(type.name());
            tag.getStyleClass().add(styleOf(type));
            setGraphic(tag);
        }
    }

    /**
     * Log message column: long messages wrap onto more lines and the row grows
     * to fit. The wrap width follows the column, so the text re-wraps whenever
     * the window is resized. Font and colour come from the cell (the theme),
     * so selected rows still look right.
     */
    private static final class WrappingCell extends TableCell<LogEntry, String> {
        private final Text text = new Text();

        WrappingCell() {
            text.fontProperty().bind(fontProperty());
            text.fillProperty().bind(textFillProperty());
            text.wrappingWidthProperty().bind(Bindings.createDoubleBinding(
                    () -> getWidth() - snappedLeftInset() - snappedRightInset(),
                    widthProperty(), paddingProperty()));
        }

        @Override
        protected void updateItem(String value, boolean empty) {
            super.updateItem(value, empty);
            if (empty || value == null) {
                setGraphic(null);
                return;
            }
            text.setText(value);
            setGraphic(text);
        }
    }

    // --------------------------------------------------------------------- rows

    /** One row of the clients table. Properties so the table refreshes on change. */
    private static final class ClientRow {
        final StringProperty clientId;
        final StringProperty ip;
        final StringProperty host;
        final ObjectProperty<ClientStatus> status;

        ClientRow(String clientId, String ip, String host, ClientStatus status) {
            this.clientId = new SimpleStringProperty(clientId);
            this.ip = new SimpleStringProperty(ip);
            this.host = new SimpleStringProperty(host);
            this.status = new SimpleObjectProperty<>(status);
        }
    }

    private record LogEntry(String time, LogType type, String text) {
    }
}
