package client.boundary;

import client.control.EquipmentRow;
import client.control.FakeEquipmentService;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Drives EquipmentScreen through its controls the way a user would.
 * Needs the JavaFX toolkit, so the tests are skipped when no display is available.
 */
class EquipmentScreenTest {

    private EquipmentScreen screen;
    private TableView<EquipmentRow> table;
    private ComboBox<String> statusBox;
    private TextField stationField;
    private Button saveButton;

    @BeforeAll
    static void startToolkit() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // another test class already started the toolkit
        } catch (Throwable noDisplay) {
            assumeTrue(false, "JavaFX toolkit unavailable: " + noDisplay);
        }
    }

    @SuppressWarnings("unchecked")
    @BeforeEach
    void buildScreen() throws Exception {
        callFx(() -> {
            Clock clock = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
            screen = new EquipmentScreen(new FakeEquipmentService(clock));
            table = (TableView<EquipmentRow>) screen.lookup(".table-view");
            statusBox = (ComboBox<String>) screen.lookup(".combo-box");
            stationField = (TextField) screen.lookup(".text-field");
            saveButton = (Button) screen.lookup(".button");
            return null;
        });
    }

    /**
     * Description: the table has the 7 columns of the Equipment table, in this order.
     * Input: a freshly created EquipmentScreen.
     * Expected: column titles ID, Type, Status, Station, Engine hours, Last status update, Version.
     */
    @Test
    void tableHasTheSevenColumns() throws Exception {
        List<String> titles = callFx(() -> table.getColumns().stream().map(TableColumn::getText).toList());
        assertEquals(List.of("ID", "Type", "Status", "Station", "Engine hours", "Last status update", "Version"), titles);
    }

    /**
     * Description: the table shows the 5 demo rows.
     * Input: a freshly created EquipmentScreen.
     * Expected: 5 rows with ids 101, 102, 103, 104, 105.
     */
    @Test
    void tableShowsTheFiveDemoRows() throws Exception {
        List<Integer> ids = callFx(() -> table.getItems().stream().map(EquipmentRow::id).toList());
        assertEquals(List.of(101, 102, 103, 104, 105), ids);
    }

    /**
     * Description: the cells show the values of the row, and the date is easy to read.
     * Input: the first row (101) of a screen whose clock is fixed at 2026-12-09 10:00.
     * Expected: ID 101, Type Ambulance, Status Available, Station 1, Engine hours 420,
     *           Last status update "2026-12-09 10:00", Version 1.
     */
    @Test
    void cellsShowTheValuesOfTheFirstRow() throws Exception {
        List<Object> cells = callFx(() -> table.getColumns().stream().map(c -> (Object) c.getCellData(0)).toList());
        assertEquals(List.of(101, "Ambulance", "Available", 1, 420, "2026-12-09 10:00", 1), cells);
    }

    /**
     * Description: the status list offers exactly the three statuses of the database.
     * Input: a freshly created EquipmentScreen.
     * Expected: Available, Reserved, OutOfService.
     */
    @Test
    void statusBoxOffersTheThreeStatuses() throws Exception {
        assertEquals(List.of("Available", "Reserved", "OutOfService"), callFx(() -> List.copyOf(statusBox.getItems())));
    }

    /**
     * Description: with no row selected the form cannot be used.
     * Input: a freshly created EquipmentScreen, nothing selected.
     * Expected: status box, station field and Save are all disabled, and the form is empty.
     */
    @Test
    void formIsDisabledAndEmptyWithNoSelection() throws Exception {
        assertTrue(callFx(statusBox::isDisabled));
        assertTrue(callFx(stationField::isDisabled));
        assertTrue(callFx(saveButton::isDisabled));
        assertNull(callFx(statusBox::getValue));
        assertEquals("", callFx(stationField::getText));
    }

    /**
     * Description: selecting a row fills the form with that row's status and station and enables it.
     * Input: select the third row (103, OutOfService, station 2).
     * Expected: status box shows "OutOfService", station field shows "2", form and Save enabled.
     */
    @Test
    void selectingARowFillsTheForm() throws Exception {
        select(2);
        assertEquals("OutOfService", callFx(statusBox::getValue));
        assertEquals("2", callFx(stationField::getText));
        assertFalse(callFx(statusBox::isDisabled));
        assertFalse(callFx(stationField::isDisabled));
        assertFalse(callFx(saveButton::isDisabled));
    }

    /**
     * Description: selecting a different row replaces what is in the form.
     * Input: select row 101, then row 105 (Reserved, station 2).
     * Expected: the form shows "Reserved" and "2".
     */
    @Test
    void selectingAnotherRowReplacesTheForm() throws Exception {
        select(0);
        select(4);
        assertEquals("Reserved", callFx(statusBox::getValue));
        assertEquals("2", callFx(stationField::getText));
    }

    /**
     * Description: Save is enabled only while the station is a whole number of 1 or more.
     * Input: a selected row, then the station field set to "", "abc", "0", "-4", "1.5", "7".
     * Expected: Save disabled for the first five values and enabled for "7".
     */
    @Test
    void saveIsEnabledOnlyForAValidStation() throws Exception {
        select(0);
        for (String bad : List.of("", "abc", "0", "-4", "1.5")) {
            setStation(bad);
            assertTrue(callFx(saveButton::isDisabled), "station \"" + bad + "\"");
        }
        setStation("7");
        assertFalse(callFx(saveButton::isDisabled));
    }

    /**
     * Description: Save writes the new status and station into the selected row and raises its version.
     * Input: select row 101, choose status "Reserved", type station "7", press Save.
     * Expected: row 101 shows Reserved, station 7, version 2, and stays selected with the form still showing "Reserved" and "7".
     */
    @Test
    void saveUpdatesTheSelectedRow() throws Exception {
        select(0);
        callFx(() -> {
            statusBox.setValue("Reserved");
            stationField.setText("7");
            saveButton.fire();
            return null;
        });
        EquipmentRow row = callFx(() -> table.getItems().get(0));
        assertEquals(101, row.id());
        assertEquals("Reserved", row.status());
        assertEquals(7, row.stationId());
        assertEquals(2, row.version());
        assertEquals(0, (int) callFx(() -> table.getSelectionModel().getSelectedIndex()));
        assertEquals("Reserved", callFx(statusBox::getValue));
        assertEquals("7", callFx(stationField::getText));
    }

    /**
     * Description: saving one row leaves the other rows as they were.
     * Input: select row 102, choose "OutOfService", type station "4", press Save.
     * Expected: rows 101, 103, 104, 105 are unchanged and the table still has 5 rows.
     */
    @Test
    void saveDoesNotChangeOtherRows() throws Exception {
        List<EquipmentRow> before = callFx(() -> List.copyOf(table.getItems()));
        select(1);
        callFx(() -> {
            statusBox.setValue("OutOfService");
            stationField.setText("4");
            saveButton.fire();
            return null;
        });
        List<EquipmentRow> after = callFx(() -> List.copyOf(table.getItems()));
        assertEquals(5, after.size());
        assertEquals(before.get(0), after.get(0));
        assertEquals(before.subList(2, 5), after.subList(2, 5));
        assertEquals("OutOfService", after.get(1).status());
        assertEquals(4, after.get(1).stationId());
    }

    /**
     * Description: changes typed in the form but not saved are dropped when another row is selected.
     * Input: select row 101, type station "9" without pressing Save, select row 102.
     * Expected: the form shows row 102's station "1", and row 101 still has station 1 and version 1.
     */
    @Test
    void unsavedChangesAreDroppedWhenSelectionChanges() throws Exception {
        select(0);
        setStation("9");
        select(1);
        assertEquals("1", callFx(stationField::getText));
        EquipmentRow first = callFx(() -> table.getItems().get(0));
        assertEquals(1, first.stationId());
        assertEquals(1, first.version());
    }

    private void select(int index) throws Exception {
        callFx(() -> {
            table.getSelectionModel().select(index);
            return null;
        });
    }

    private void setStation(String text) throws Exception {
        callFx(() -> {
            stationField.setText(text);
            return null;
        });
    }

    private static <T> T callFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }
}
