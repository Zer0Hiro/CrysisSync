package client.boundary;

import client.control.ResourcePoolClientController;
import common.entity.resource.ResourceStatus;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Drives ResourcePoolScreen through its controls the way a user would.
 * Needs the JavaFX toolkit, so the tests are skipped when no display is available.
 */
class ResourcePoolScreenTest {

    private static final String SEEDED = "2026-12-09 10:00";

    private ResourcePoolScreen screen;
    private TableView<List<String>> table;
    private ComboBox<ResourceStatus> statusBox;
    private TextField stationField;
    private Button statusButton;
    private Button transferButton;
    private Label errorLabel;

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
            screen = new ResourcePoolScreen(new ResourcePoolClientController(clock));
            table = (TableView<List<String>>) screen.lookup(".table-view");
            statusBox = (ComboBox<ResourceStatus>) screen.lookup(".combo-box");
            stationField = (TextField) screen.lookup(".text-field");
            List<Node> buttons = new ArrayList<>(screen.lookupAll(".button"));
            statusButton = (Button) buttons.get(0);
            transferButton = (Button) buttons.get(1);
            errorLabel = (Label) screen.lookup(".danger");
            return null;
        });
    }

    /**
     * Description: the table has a column for each Equipment attribute in the class diagram.
     * Input: a freshly created ResourcePoolScreen.
     * Expected: ID, Type, Status, Station, Engine hours, Last status update.
     */
    @Test
    void tableHasTheEquipmentColumns() throws Exception {
        List<String> titles = callFx(() -> table.getColumns().stream().map(TableColumn::getText).toList());
        assertEquals(List.of("ID", "Type", "Status", "Station", "Engine hours", "Last status update"), titles);
    }

    /**
     * Description: the screen loads and shows the pool as soon as it is created.
     * Input: a freshly created ResourcePoolScreen.
     * Expected: 5 rows, and the first row's cells read 101, Ambulance, Available, 1, 420, 2026-12-09 10:00.
     */
    @Test
    void screenShowsThePool() throws Exception {
        assertEquals(5, callFx(() -> table.getItems().size()));
        assertEquals(List.of("101", "Ambulance", "Available", "1", "420", SEEDED), cells(0));
    }

    /**
     * Description: the status list offers exactly the assignment's three statuses.
     * Input: a freshly created ResourcePoolScreen.
     * Expected: shown as Available, Reserved, OutOfService.
     */
    @Test
    void statusBoxOffersTheThreeStatuses() throws Exception {
        List<String> shown = callFx(() -> statusBox.getItems().stream()
                .map(status -> statusBox.getConverter().toString(status)).toList());
        assertEquals(List.of("Available", "Reserved", "OutOfService"), shown);
    }

    /**
     * Description: with no row selected the actions cannot be used.
     * Input: a freshly created ResourcePoolScreen, nothing selected.
     * Expected: status box, station field, Update status and Transfer are disabled.
     */
    @Test
    void actionsAreDisabledWithNoSelection() throws Exception {
        assertTrue(callFx(statusBox::isDisabled));
        assertTrue(callFx(stationField::isDisabled));
        assertTrue(callFx(statusButton::isDisabled));
        assertTrue(callFx(transferButton::isDisabled));
    }

    /**
     * Description: selecting a row fills the form with its status and station.
     * Input: select the third row (103, OutOfService, station 2).
     * Expected: status box OUT_OF_SERVICE, station field "2", both buttons enabled.
     */
    @Test
    void selectingARowFillsTheForm() throws Exception {
        select(2);
        assertEquals(ResourceStatus.OUT_OF_SERVICE, callFx(statusBox::getValue));
        assertEquals("2", callFx(stationField::getText));
        assertFalse(callFx(statusButton::isDisabled));
        assertFalse(callFx(transferButton::isDisabled));
    }

    /**
     * Description: Update status changes the selected item's status and keeps it selected.
     * Input: select row 101, choose RESERVED, press Update status.
     * Expected: row 101 shows Reserved, station still 1, and is still selected.
     */
    @Test
    void updateStatusChangesTheSelectedRow() throws Exception {
        select(0);
        callFx(() -> {
            statusBox.setValue(ResourceStatus.RESERVED);
            statusButton.fire();
            return null;
        });
        assertEquals(List.of("101", "Ambulance", "Reserved", "1", "420", SEEDED), cells(0));
        assertEquals(0, (int) callFx(() -> table.getSelectionModel().getSelectedIndex()));
        assertEquals(ResourceStatus.RESERVED, callFx(statusBox::getValue));
    }

    /**
     * Description: Transfer moves the selected item to the typed station and keeps it selected.
     * Input: select row 102, type station " 7 ", press Transfer.
     * Expected: row 102 shows station 7, status still Available, and is still selected.
     */
    @Test
    void transferChangesTheStation() throws Exception {
        select(1);
        callFx(() -> {
            stationField.setText(" 7 ");
            transferButton.fire();
            return null;
        });
        assertEquals(List.of("102", "FireTruck", "Available", "7", "890", SEEDED), cells(1));
        assertEquals(1, (int) callFx(() -> table.getSelectionModel().getSelectedIndex()));
        assertEquals("7", callFx(stationField::getText));
    }

    /**
     * Description: Transfer is enabled only while the station is a whole number of 1 or more.
     * Input: a selected row, then the station set to "", "abc", "0", "-4", "1.5", then "7".
     * Expected: Transfer disabled for the first five and enabled for "7".
     */
    @Test
    void transferNeedsAValidStation() throws Exception {
        select(0);
        for (String bad : List.of("", "abc", "0", "-4", "1.5")) {
            setStation(bad);
            assertTrue(callFx(transferButton::isDisabled), "station \"" + bad + "\"");
        }
        setStation("7");
        assertFalse(callFx(transferButton::isDisabled));
    }

    /**
     * Description: an edit that was not applied is dropped when another row is selected.
     * Input: select row 101, type station "9" without pressing Transfer, select row 102.
     * Expected: the field shows row 102's station "1" and row 101 still has station 1.
     */
    @Test
    void unappliedEditsAreDroppedWhenSelectionChanges() throws Exception {
        select(0);
        setStation("9");
        select(1);
        assertEquals("1", callFx(stationField::getText));
        assertEquals("1", cells(0).get(3));
    }

    /**
     * Description: showResources replaces the table content with the rows it is given.
     * Input: showResources with one row "7\tGenerator\tReserved\t4\t12\t2026-01-01 08:00".
     * Expected: the table has exactly that one row, split into the six cells.
     */
    @Test
    void showResourcesReplacesTheRows() throws Exception {
        callFx(() -> {
            screen.showResources(List.of("7\tGenerator\tReserved\t4\t12\t2026-01-01 08:00"));
            return null;
        });
        assertEquals(1, callFx(() -> table.getItems().size()));
        assertEquals(List.of("7", "Generator", "Reserved", "4", "12", "2026-01-01 08:00"), cells(0));
    }

    /**
     * Description: errors from the controller appear on the screen, also from a background thread,
     *              and disappear on the next action.
     * Input: showError("Server unavailable") from the test thread, then select row 101 and press Update status.
     * Expected: first the label is visible with that text, then it is hidden.
     */
    @Test
    void errorsAreShownAndClearedOnTheNextAction() throws Exception {
        screen.showError("Server unavailable");
        assertEquals("Server unavailable", callFx(errorLabel::getText));
        assertTrue(callFx(errorLabel::isVisible));
        select(0);
        callFx(() -> {
            statusButton.fire();
            return null;
        });
        assertFalse(callFx(errorLabel::isVisible));
    }

    private List<String> cells(int row) throws Exception {
        return callFx(() -> table.getColumns().stream().map(c -> String.valueOf(c.getCellData(row))).toList());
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
