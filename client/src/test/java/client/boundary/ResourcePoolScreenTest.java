package client.boundary;

import client.control.FakeServerClient;
import client.control.ResourcePoolClientController;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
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

    private FakeServerClient server;
    private Parent root;
    private ResourcePoolScreen screen;
    private TableView<List<String>> table;
    private ComboBox<String> statusBox;
    private TextField stationField;
    private Button updateButton;
    private Label successLabel;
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
        // Closing the Conflict alert closes the only window; JavaFX must keep running for the next test.
        Platform.setImplicitExit(false);
    }

    @SuppressWarnings("unchecked")
    @BeforeEach
    void buildScreen() throws Exception {
        callFx(() -> {
            server = new FakeServerClient();
            FXMLLoader loader = new FXMLLoader(ResourcePoolScreen.class.getResource(ResourcePoolScreen.FXML));
            root = loader.load();
            screen = loader.getController();
            screen.setController(new ResourcePoolClientController(server));
            table = (TableView<List<String>>) root.lookup(".table-view");
            statusBox = (ComboBox<String>) root.lookup(".combo-box");
            stationField = (TextField) root.lookup(".text-field");
            updateButton = (Button) root.lookup(".button");
            successLabel = (Label) root.lookup(".success");
            errorLabel = (Label) root.lookup(".danger");
            return null;
        });
    }

    @AfterEach
    void closeConflictAlert() throws Exception {
        callFx(() -> {
            conflictAlertWindow().ifPresent(Window::hide);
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
        assertEquals(List.of("Available", "Reserved", "OutOfService"),
                callFx(() -> List.copyOf(statusBox.getItems())));
    }

    /**
     * Description: with no row selected the actions cannot be used.
     * Input: a freshly created ResourcePoolScreen, nothing selected.
     * Expected: status box, station field and Update are disabled.
     */
    @Test
    void actionsAreDisabledWithNoSelection() throws Exception {
        assertTrue(callFx(statusBox::isDisabled));
        assertTrue(callFx(stationField::isDisabled));
        assertTrue(callFx(updateButton::isDisabled));
    }

    /**
     * Description: selecting a row fills the form with its status and station.
     * Input: select the third row (103, OutOfService, station 2).
     * Expected: status box "OutOfService", station field "2", Update enabled.
     */
    @Test
    void selectingARowFillsTheForm() throws Exception {
        select(2);
        assertEquals("OutOfService", callFx(statusBox::getValue));
        assertEquals("2", callFx(stationField::getText));
        assertFalse(callFx(updateButton::isDisabled));
    }

    /**
     * Description: Task2 asks for one save of status and station, so there is one button.
     * Input: a freshly created ResourcePoolScreen.
     * Expected: exactly one button, labelled "Update".
     */
    @Test
    void screenHasOneUpdateButton() throws Exception {
        assertEquals(1, callFx(() -> root.lookupAll(".button").size()));
        assertEquals("Update", callFx(updateButton::getText));
    }

    /**
     * Description: Update saves the chosen status and station together and keeps the item selected.
     * Input: select row 101, choose "Reserved", type station " 7 ", press Update.
     * Expected: row 101 shows Reserved at station 7, is still selected, and the form shows the same.
     */
    @Test
    void updateSavesStatusAndStation() throws Exception {
        select(0);
        callFx(() -> {
            statusBox.setValue("Reserved");
            stationField.setText(" 7 ");
            updateButton.fire();
            return null;
        });
        assertEquals(List.of("101", "Ambulance", "Reserved", "7", "420", SEEDED), cells(0));
        assertEquals(0, (int) callFx(() -> table.getSelectionModel().getSelectedIndex()));
        assertEquals("Reserved", callFx(statusBox::getValue));
        assertEquals("7", callFx(stationField::getText));
    }

    /**
     * Description: Update is enabled only while the station is a whole number of 1 or more.
     * Input: a selected row, then the station set to "", "abc", "0", "-4", "1.5", then "7".
     * Expected: Update disabled for the first five and enabled for "7".
     */
    @Test
    void updateNeedsAValidStation() throws Exception {
        select(0);
        for (String bad : List.of("", "abc", "0", "-4", "1.5")) {
            setStation(bad);
            assertTrue(callFx(updateButton::isDisabled), "station \"" + bad + "\"");
        }
        setStation("7");
        assertFalse(callFx(updateButton::isDisabled));
    }

    /**
     * Description: an edit that was not applied is dropped when another row is selected.
     * Input: select row 101, type station "9" without pressing Update, select row 102.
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
     * Input: showError("Server unavailable") from the test thread, then select row 101 and press Update.
     * Expected: first the label is visible with that text, then it is hidden.
     */
    @Test
    void errorsAreShownAndClearedOnTheNextAction() throws Exception {
        screen.showError("Server unavailable");
        assertEquals("Server unavailable", callFx(errorLabel::getText));
        assertTrue(callFx(errorLabel::isVisible));
        select(0);
        callFx(() -> {
            updateButton.fire();
            return null;
        });
        assertFalse(callFx(errorLabel::isVisible));
    }

    /**
     * Description: another client's update must not erase what this user is typing.
     * Input: select row 101, choose "Reserved", type station "9", then a push that changes item 105.
     * Expected: row 105 shows the change; row 101 is still selected with "Reserved" and "9" in the form.
     */
    @Test
    void anotherClientsUpdateKeepsWhatIsBeingTyped() throws Exception {
        select(0);
        callFx(() -> {
            statusBox.setValue("Reserved");
            stationField.setText("9");
            server.pushAvailable(105, 4);
            return null;
        });
        assertEquals("4", cells(4).get(3));
        assertEquals(0, (int) callFx(() -> table.getSelectionModel().getSelectedIndex()));
        assertEquals("Reserved", callFx(statusBox::getValue));
        assertEquals("9", callFx(stationField::getText));
    }

    /**
     * Description: when the selected item itself changes, the form shows what the server now holds.
     * Input: select row 101, type station "9", then a push that moves item 101 to station 2.
     * Expected: row 101 and the station field both show "2".
     */
    @Test
    void anUpdateToTheSelectedItemRefillsTheForm() throws Exception {
        select(0);
        setStation("9");
        callFx(() -> {
            server.pushAvailable(101, 2);
            return null;
        });
        assertEquals("2", cells(0).get(3));
        assertEquals("2", callFx(stationField::getText));
    }

    /**
     * Description: the race of Task2 B.4. The client that loses gets the Conflict alert, which stays
     *              open after the winner's update arrives.
     * Input: select row 101, choose "Reserved", type station "3"; another client reserves 101 for
     *        station 2; press Update; then the winner's push arrives.
     * Expected: an open Conflict alert with the server's reason, no red or green line, and row 101
     *           and the form show Reserved at station 2.
     */
    @Test
    void theLoserOfARaceSeesTheConflictAndTheWinnersRow() throws Exception {
        select(0);
        callFx(() -> {
            statusBox.setValue("Reserved");
            stationField.setText("3");
            Runnable winnersPush = server.reservedElsewhere(101, 2);
            updateButton.fire();
            winnersPush.run();
            return null;
        });
        DialogPane alert = callFx(() -> conflictAlertWindow().map(w -> (DialogPane) w.getScene().getRoot()))
                .orElseThrow(() -> new AssertionError("no Conflict alert is open"));
        assertEquals("Equipment 101 was changed by another client before your update.",
                callFx(alert::getContentText));
        assertFalse(callFx(errorLabel::isVisible));
        assertFalse(callFx(successLabel::isVisible));
        assertEquals(List.of("101", "Ambulance", "Reserved", "2", "420", SEEDED), cells(0));
        assertEquals("Reserved", callFx(statusBox::getValue));
        assertEquals("2", callFx(stationField::getText));
    }

    /**
     * Description: a saved update shows the green confirmation, and the next Update clears it.
     * Input: select row 101, choose "Reserved", type station "7", press Update; then press Update again
     *        with the server set to refuse.
     * Expected: first the green line "Equipment 101 updated: Reserved at station 7.", then only the
     *           red line with the refusal.
     */
    @Test
    void savedUpdateShowsAGreenConfirmation() throws Exception {
        select(0);
        callFx(() -> {
            statusBox.setValue("Reserved");
            stationField.setText("7");
            updateButton.fire();
            return null;
        });
        assertTrue(callFx(successLabel::isVisible));
        assertEquals("Equipment 101 updated: Reserved at station 7.", callFx(successLabel::getText));
        assertFalse(callFx(errorLabel::isVisible));

        server.refuse("Server unavailable");
        callFx(() -> {
            updateButton.fire();
            return null;
        });
        assertFalse(callFx(successLabel::isVisible));
        assertEquals("Server unavailable", callFx(errorLabel::getText));
    }

    /** The open Conflict alert: a showing window whose content is a dialog. */
    private static Optional<Window> conflictAlertWindow() {
        return Window.getWindows().stream()
                .filter(Window::isShowing)
                .filter(w -> Objects.nonNull(w.getScene()))
                .filter(w -> w.getScene().getRoot() instanceof DialogPane)
                .findFirst();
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
