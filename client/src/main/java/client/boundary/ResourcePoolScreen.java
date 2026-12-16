package client.boundary;

import client.control.ClientListener;
import client.control.ResourcePoolClientController;
import common.FxThread;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Modality;

import java.util.List;

/**
 * Resource pool screen (class_ecb): controller of ResourcePoolScreen.fxml. The layout is in
 * the FXML (edit it in Scene Builder); this class fills it and handles its events.
 * The equipment table, and under it the form for the selected item: choose a status and a
 * station, then Update saves both (Task2 B.3). A saved update shows a green message, a
 * reservation lost to another client opens the Conflict alert, and any other refusal shows the
 * server's reason in red. The table is loaded once after login and then follows the server's
 * pushes on its own.
 */
public class ResourcePoolScreen implements ClientListener {

    /** FXML layout of this screen, next to this class on the classpath. */
    public static final String FXML = "ResourcePoolScreen.fxml";

    // Positions in each row of ResourcePoolClientController.
    private static final int ID = 0;
    private static final int STATUS = 2;
    private static final int STATION = 3;

    @FXML private TableView<List<String>> table;
    @FXML private TableColumn<List<String>, String> idColumn;
    @FXML private TableColumn<List<String>, String> typeColumn;
    @FXML private TableColumn<List<String>, String> statusColumn;
    @FXML private TableColumn<List<String>, String> stationColumn;
    @FXML private TableColumn<List<String>, String> hoursColumn;
    @FXML private TableColumn<List<String>, String> updatedColumn;
    @FXML private ComboBox<String> statusBox;
    @FXML private TextField stationField;
    @FXML private Button updateButton;
    @FXML private Label successLabel;
    @FXML private Label errorLabel;

    private ResourcePoolClientController controller;
    private Alert conflictAlert;
    /** True while an update waits for the server's answer, so Update cannot send it twice. */
    private final BooleanProperty updating = new SimpleBooleanProperty(false);

    /** Called by FXMLLoader once the @FXML fields are set. */
    @FXML
    private void initialize() {
        // Same order as the values in each row of ResourcePoolClientController.
        List<TableColumn<List<String>, String>> columns =
                List.of(idColumn, typeColumn, statusColumn, stationColumn, hoursColumn, updatedColumn);
        for (int i = 0; i < columns.size(); i++) {
            int index = i;
            columns.get(i).setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().get(index)));
        }

        BooleanBinding noSelection = table.getSelectionModel().selectedItemProperty().isNull();
        BooleanBinding badStation = Bindings.createBooleanBinding(
                () -> !isValidStation(stationField.getText()), stationField.textProperty());
        statusBox.disableProperty().bind(noSelection);
        stationField.disableProperty().bind(noSelection);
        updateButton.disableProperty().bind(noSelection.or(badStation).or(updating));

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> fillForm(row));
    }

    /** Connects the screen to its control class and shows the pool. Call once, after loading. */
    public void setController(ResourcePoolClientController controller) {
        this.controller = controller;
        statusBox.getItems().setAll(controller.statusChoices());
        controller.addListener(this);
        controller.loadPool();
    }

    @FXML
    public void onUpdateStatusClicked() {
        if (updating.get()) {
            return;
        }
        hide(successLabel);
        hide(errorLabel);
        updating.set(true);
        controller.updateEquipmentStatus(selectedId(), statusBox.getValue(),
                        Integer.parseInt(stationField.getText().strip()))
                .whenComplete((done, failure) -> FxThread.run(() -> updating.set(false)));
    }

    /**
     * Replaces the table rows, keeping the same item selected. If that item did not change, the
     * status and station being edited stay, so another user's update does not erase them.
     */
    public void showResources(List<String> rows) {
        List<String> selected = table.getSelectionModel().getSelectedItem();
        String status = statusBox.getValue();
        String station = stationField.getText();
        table.getSelectionModel().clearSelection();
        table.getItems().setAll(rows.stream()
                .map(row -> List.of(row.split(ResourcePoolClientController.COLUMN_SEPARATOR)))
                .toList());
        if (selected == null) {
            return;
        }
        table.getItems().stream()
                .filter(row -> row.get(ID).equals(selected.get(ID)))
                .findFirst()
                .ifPresent(row -> {
                    table.getSelectionModel().select(row);
                    if (row.equals(selected)) {
                        statusBox.setValue(status);
                        stationField.setText(station);
                    }
                });
    }

    @Override
    public void onServerResponse(Object response) {
        if (response instanceof List<?> rows) {
            FxThread.run(() -> showResources(rows.stream().map(String::valueOf).toList()));
        }
    }

    @Override
    public void showError(String message) {
        FxThread.run(() -> {
            hide(successLabel);
            show(errorLabel, message);
        });
    }

    @Override
    public void showSuccess(String message) {
        FxThread.run(() -> {
            hide(errorLabel);
            show(successLabel, message);
        });
    }

    /**
     * Opens the Conflict alert, or updates the one already open. It does not block the screen,
     * so the table keeps following the pushes and shows the winner's row behind it.
     */
    @Override
    public void showConflict(String message) {
        FxThread.run(() -> {
            hide(successLabel);
            if (conflictAlert == null) {
                conflictAlert = new Alert(Alert.AlertType.WARNING);
                conflictAlert.setTitle("Conflict");
                conflictAlert.setHeaderText("Another client updated this item first");
                conflictAlert.initModality(Modality.NONE);
                if (table.getScene() != null) {
                    conflictAlert.initOwner(table.getScene().getWindow());
                }
            }
            conflictAlert.setContentText(message);
            if (!conflictAlert.isShowing()) {
                conflictAlert.show();
            }
        });
    }

    private void fillForm(List<String> row) {
        if (row == null) {
            statusBox.setValue(null);
            stationField.clear();
            return;
        }
        statusBox.setValue(row.get(STATUS));
        stationField.setText(row.get(STATION));
    }

    private int selectedId() {
        return Integer.parseInt(table.getSelectionModel().getSelectedItem().get(ID));
    }

    private static void show(Label label, String message) {
        label.setText(message);
        label.setVisible(true);
        label.setManaged(true);
    }

    private static void hide(Label label) {
        label.setText("");
        label.setVisible(false);
        label.setManaged(false);
    }

    private static boolean isValidStation(String station) {
        try {
            return Integer.parseInt(station.strip()) >= 1;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
