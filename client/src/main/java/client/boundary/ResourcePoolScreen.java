package client.boundary;

import client.control.ClientListener;
import client.control.ResourcePoolClientController;
import common.entity.resource.ResourceStatus;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/**
 * Resource pool screen (class_ecb): the equipment table, and under it the actions on the
 * selected item: update its status, or transfer it to another station.
 * Success and conflict messages are not shown yet (CS-25).
 */
public class ResourcePoolScreen extends BorderPane implements ClientListener {

    // Same order as the columns in each row of ResourcePoolClientController.
    private static final List<String> COLUMNS =
            List.of("ID", "Type", "Status", "Station", "Engine hours", "Last status update");
    private static final int ID = 0;
    private static final int STATUS = 2;
    private static final int STATION = 3;

    private final ResourcePoolClientController controller;
    private final TableView<List<String>> table = new TableView<>();
    private final ComboBox<ResourceStatus> statusBox = new ComboBox<>();
    private final TextField stationField = new TextField();
    private final Button statusButton = new Button("Update status");
    private final Button transferButton = new Button("Transfer");
    private final Label errorLabel = new Label();

    public ResourcePoolScreen(ResourcePoolClientController controller) {
        this.controller = controller;
        buildTable();
        buildForm();
        controller.addListener(this);
        controller.loadPool();
    }

    public void onUpdateStatusClicked() {
        clearError();
        controller.updateEquipmentStatus(selectedId(), statusBox.getValue());
    }

    public void onTransferClicked() {
        clearError();
        controller.transferEquipment(selectedId(), Integer.parseInt(stationField.getText().strip()));
    }

    /** Replaces the table rows, keeping the same item selected. */
    public void showResources(List<String> rows) {
        List<String> selected = table.getSelectionModel().getSelectedItem();
        String selectedId = selected == null ? null : selected.get(ID);
        table.getSelectionModel().clearSelection();
        table.getItems().setAll(rows.stream()
                .map(row -> List.of(row.split(ResourcePoolClientController.COLUMN_SEPARATOR)))
                .toList());
        table.getItems().stream()
                .filter(row -> row.get(ID).equals(selectedId))
                .findFirst()
                .ifPresent(row -> table.getSelectionModel().select(row));
    }

    @Override
    public void onServerResponse(Object response) {
        if (response instanceof List<?> rows) {
            onFxThread(() -> showResources(rows.stream().map(String::valueOf).toList()));
        }
    }

    @Override
    public void showError(String message) {
        onFxThread(() -> {
            errorLabel.setText(message);
            errorLabel.setVisible(true);
            errorLabel.setManaged(true);
        });
    }

    private void buildTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        for (int i = 0; i < COLUMNS.size(); i++) {
            int index = i;
            TableColumn<List<String>, String> column = new TableColumn<>(COLUMNS.get(i));
            column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().get(index)));
            table.getColumns().add(column);
        }
        setCenter(table);
    }

    private void buildForm() {
        statusBox.setItems(FXCollections.observableArrayList(
                ResourceStatus.AVAILABLE, ResourceStatus.RESERVED, ResourceStatus.OUT_OF_SERVICE));
        statusBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ResourceStatus status) {
                return status == null ? "" : ResourcePoolClientController.label(status);
            }

            @Override
            public ResourceStatus fromString(String text) {
                throw new UnsupportedOperationException("The status box is not editable");
            }
        });
        stationField.setPromptText("Station number");

        BooleanBinding noSelection = table.getSelectionModel().selectedItemProperty().isNull();
        BooleanBinding badStation = Bindings.createBooleanBinding(
                () -> !isValidStation(stationField.getText()), stationField.textProperty());
        statusBox.disableProperty().bind(noSelection);
        stationField.disableProperty().bind(noSelection);
        statusButton.disableProperty().bind(noSelection);
        transferButton.disableProperty().bind(noSelection.or(badStation));

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> fillForm(row));
        statusButton.setOnAction(e -> onUpdateStatusClicked());
        transferButton.setOnAction(e -> onTransferClicked());

        HBox actions = new HBox(8, new Label("Status"), statusBox, statusButton,
                new Label("Station"), stationField, transferButton);
        actions.setAlignment(Pos.CENTER_LEFT);

        errorLabel.getStyleClass().add("danger");
        clearError();

        VBox bottom = new VBox(8, actions, errorLabel);
        bottom.setPadding(new Insets(12));
        setBottom(bottom);
    }

    private void fillForm(List<String> row) {
        if (row == null) {
            statusBox.setValue(null);
            stationField.clear();
            return;
        }
        statusBox.setValue(statusBox.getItems().stream()
                .filter(status -> ResourcePoolClientController.label(status).equals(row.get(STATUS)))
                .findFirst()
                .orElse(null));
        stationField.setText(row.get(STATION));
    }

    private int selectedId() {
        return Integer.parseInt(table.getSelectionModel().getSelectedItem().get(ID));
    }

    private void clearError() {
        errorLabel.setText("");
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private static boolean isValidStation(String station) {
        try {
            return Integer.parseInt(station.strip()) >= 1;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private static void onFxThread(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
