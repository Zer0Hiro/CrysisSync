package client.boundary;

import client.control.EquipmentInput;
import client.control.EquipmentRow;
import client.control.EquipmentService;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.ReadOnlyObjectWrapper;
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

import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/**
 * Equipment table with an update form under it. Pick a row, change its status or
 * station, press Save. Rows come from and changes go to the EquipmentService.
 * Success and conflict messages are not shown yet (CS-25).
 */
public class EquipmentScreen extends BorderPane {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final EquipmentService service;
    private final TableView<EquipmentRow> table = new TableView<>();
    private final ComboBox<String> statusBox = new ComboBox<>();
    private final TextField stationField = new TextField();
    private final Button saveButton = new Button("Save");

    public EquipmentScreen(EquipmentService service) {
        this.service = service;
        buildTable();
        buildForm();
    }

    private void buildTable() {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        addColumn("ID", EquipmentRow::id);
        addColumn("Type", EquipmentRow::type);
        addColumn("Status", EquipmentRow::status);
        addColumn("Station", EquipmentRow::stationId);
        addColumn("Engine hours", EquipmentRow::engineHours);
        addColumn("Last status update", row -> TIME.format(row.lastStatusUpdate()));
        addColumn("Version", EquipmentRow::version);
        table.setItems(FXCollections.observableArrayList(service.loadAll()));
        setCenter(table);
    }

    private <T> void addColumn(String title, Function<EquipmentRow, T> value) {
        TableColumn<EquipmentRow, T> column = new TableColumn<>(title);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    private void buildForm() {
        statusBox.setItems(FXCollections.observableArrayList(EquipmentRow.STATUSES));
        stationField.setPromptText("Station number");

        BooleanBinding noSelection = table.getSelectionModel().selectedItemProperty().isNull();
        BooleanBinding badStation = Bindings.createBooleanBinding(
                () -> !EquipmentInput.isValidStation(stationField.getText()), stationField.textProperty());
        statusBox.disableProperty().bind(noSelection);
        stationField.disableProperty().bind(noSelection);
        saveButton.disableProperty().bind(noSelection.or(badStation));

        table.getSelectionModel().selectedItemProperty().addListener((obs, old, row) -> fillForm(row));
        saveButton.setOnAction(e -> save());

        HBox form = new HBox(8, new Label("Status"), statusBox, new Label("Station"), stationField, saveButton);
        form.setAlignment(Pos.CENTER_LEFT);
        form.setPadding(new Insets(12));
        setBottom(form);
    }

    private void fillForm(EquipmentRow row) {
        if (row == null) {
            statusBox.setValue(null);
            stationField.clear();
        } else {
            statusBox.setValue(row.status());
            stationField.setText(String.valueOf(row.stationId()));
        }
    }

    private void save() {
        int index = table.getSelectionModel().getSelectedIndex();
        EquipmentRow selected = table.getItems().get(index);
        EquipmentRow updated = service.update(
                selected.id(), statusBox.getValue(), EquipmentInput.parseStation(stationField.getText()));
        table.getItems().set(index, updated);
        table.getSelectionModel().select(index);
    }
}
