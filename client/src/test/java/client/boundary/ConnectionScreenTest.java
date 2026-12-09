package client.boundary;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Drives ConnectionScreen through its controls the way a user would.
 * Needs the JavaFX toolkit, so the tests are skipped when no display is available.
 */
class ConnectionScreenTest {

    private ConnectionScreen screen;
    private TextField hostField;
    private TextField portField;
    private Button connectButton;
    private Label errorLabel;
    private final List<String> connectedHosts = new ArrayList<>();
    private final List<Integer> connectedPorts = new ArrayList<>();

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

    @BeforeEach
    void buildScreen() throws Exception {
        callFx(() -> {
            screen = new ConnectionScreen();
            List<Node> textFields = new ArrayList<>(screen.lookupAll(".text-field"));
            hostField = (TextField) textFields.get(0);
            portField = (TextField) textFields.get(1);
            connectButton = (Button) screen.lookup(".button");
            errorLabel = (Label) screen.lookup(".danger");
            screen.setOnConnect((host, port) -> {
                connectedHosts.add(host);
                connectedPorts.add(port);
            });
            return null;
        });
    }

    /**
     * Description: a new screen has two input fields, a Connect button and no visible error.
     * Input: a freshly created ConnectionScreen, nothing typed or clicked.
     * Expected: 2 text fields, button text "Connect", error label hidden and empty.
     */
    @Test
    void screenHasHostPortButtonAndHiddenErrorLabel() throws Exception {
        assertEquals(2, callFx(() -> screen.lookupAll(".text-field").size()));
        assertEquals("Connect", callFx(connectButton::getText));
        assertFalse(errorVisible());
        assertEquals("", errorText());
    }

    /**
     * Description: the fields start empty and the hint text does not push the user to localhost.
     * Input: a freshly created ConnectionScreen.
     * Expected: host and port texts are "", and the host hint contains neither "localhost" nor "127.0.0.1".
     */
    @Test
    void fieldsStartEmptyAndNothingIsHardCoded() throws Exception {
        assertEquals("", callFx(hostField::getText));
        assertEquals("", callFx(portField::getText));
        String hostHint = callFx(hostField::getPromptText);
        assertFalse(hostHint.toLowerCase().contains("localhost"));
        assertFalse(hostHint.contains("127.0.0.1"));
    }

    /**
     * Description: pressing Enter on the screen should press Connect.
     * Input: a freshly created ConnectionScreen.
     * Expected: the Connect button is the default button.
     */
    @Test
    void connectIsTheDefaultButton() throws Exception {
        assertTrue(callFx(connectButton::isDefaultButton));
    }

    /**
     * Description: an empty host shows an error and does not connect.
     * Input: host "", port "5555", then Connect.
     * Expected: error label visible with a message, handler not called.
     */
    @Test
    void emptyHostShowsAnErrorAndDoesNotConnect() throws Exception {
        press("", "5555");
        assertTrue(errorVisible());
        assertFalse(errorText().isBlank());
        assertTrue(connectedHosts.isEmpty());
    }

    /**
     * Description: a host with a space inside shows an error and does not connect.
     * Input: host "my server", port "5555", then Connect.
     * Expected: error label visible, handler not called.
     */
    @Test
    void hostWithSpacesShowsAnErrorAndDoesNotConnect() throws Exception {
        press("my server", "5555");
        assertTrue(errorVisible());
        assertTrue(connectedHosts.isEmpty());
    }

    /**
     * Description: an empty port shows an error and does not connect.
     * Input: host "192.168.1.20", port "", then Connect.
     * Expected: error label visible, handler not called.
     */
    @Test
    void emptyPortShowsAnErrorAndDoesNotConnect() throws Exception {
        press("192.168.1.20", "");
        assertTrue(errorVisible());
        assertTrue(connectedHosts.isEmpty());
    }

    /**
     * Description: a port that is not a number shows an error and does not connect.
     * Input: host "192.168.1.20", port "abc", then Connect.
     * Expected: error label visible, handler not called.
     */
    @Test
    void textPortShowsAnErrorAndDoesNotConnect() throws Exception {
        press("192.168.1.20", "abc");
        assertTrue(errorVisible());
        assertTrue(connectedHosts.isEmpty());
    }

    /**
     * Description: a port outside 1 to 65535 shows an error and does not connect.
     * Input: host "192.168.1.20" with port "0", then again with port "65536", Connect each time.
     * Expected: error label visible after each attempt, handler never called.
     */
    @Test
    void portOutOfRangeShowsAnErrorAndDoesNotConnect() throws Exception {
        press("192.168.1.20", "0");
        assertTrue(errorVisible());
        press("192.168.1.20", "65536");
        assertTrue(errorVisible());
        assertTrue(connectedHosts.isEmpty());
    }

    /**
     * Description: when both fields are bad, the host problem is the one shown.
     * Input: Connect with host "" and port "", then with host "" and port "5555", then with host "192.168.1.20" and port "".
     * Expected: the first two attempts show the same (host) message, the third shows a different (port) message.
     */
    @Test
    void bothFieldsEmptyReportsTheHostFirst() throws Exception {
        press("", "");
        String bothEmpty = errorText();
        press("", "5555");
        assertEquals(errorText(), bothEmpty);
        press("192.168.1.20", "");
        assertNotEquals(errorText(), bothEmpty);
    }

    /**
     * Description: valid input is handed to the handler as a host text and a port number.
     * Input: host "192.168.1.20", port "5555", then Connect.
     * Expected: handler called once with "192.168.1.20" and 5555, error label hidden.
     */
    @Test
    void validInputCallsTheHandlerOnceWithHostAndPortNumber() throws Exception {
        press("192.168.1.20", "5555");
        assertEquals(List.of("192.168.1.20"), connectedHosts);
        assertEquals(List.of(5555), connectedPorts);
        assertFalse(errorVisible());
    }

    /**
     * Description: spaces around the host and port are removed before the handler gets them.
     * Input: host "  crisis-server.lab  ", port " 8080 ", then Connect.
     * Expected: handler called with "crisis-server.lab" and 8080.
     */
    @Test
    void handlerGetsTheHostAndPortWithoutSurroundingSpaces() throws Exception {
        press("  crisis-server.lab  ", " 8080 ");
        assertEquals(List.of("crisis-server.lab"), connectedHosts);
        assertEquals(List.of(8080), connectedPorts);
    }

    /**
     * Description: the lowest and highest allowed ports are accepted.
     * Input: host "host" with port "1", then with port "65535", Connect each time.
     * Expected: handler called with ports 1 and 65535, no error shown.
     */
    @Test
    void portLimitsAreAccepted() throws Exception {
        press("host", "1");
        press("host", "65535");
        assertEquals(List.of(1, 65535), connectedPorts);
        assertFalse(errorVisible());
    }

    /**
     * Description: an error message goes away once the user fixes the input and connects again.
     * Input: Connect with host "" and port "5555", then with host "192.168.1.20" and port "5555".
     * Expected: error visible after the first attempt; after the second it is hidden and empty, and the handler was called once.
     */
    @Test
    void errorDisappearsAfterACorrectedAttempt() throws Exception {
        press("", "5555");
        assertTrue(errorVisible());
        press("192.168.1.20", "5555");
        assertFalse(errorVisible());
        assertEquals("", errorText());
        assertEquals(1, connectedHosts.size());
    }

    /**
     * Description: a new problem replaces the old error message.
     * Input: Connect with host "" and port "5555", then with host "192.168.1.20" and port "abc".
     * Expected: the second message differs from the first, and the error label stays visible.
     */
    @Test
    void errorMessageIsReplacedByTheNextProblem() throws Exception {
        press("", "5555");
        String hostProblem = errorText();
        press("192.168.1.20", "abc");
        assertNotEquals(hostProblem, errorText());
        assertTrue(errorVisible());
    }

    /**
     * Description: the error label takes no room in the layout while there is no error.
     * Input: a new screen, then Connect with empty fields, then Connect with host "host" and port "5555".
     * Expected: label not managed at first, managed while the error shows, not managed again after valid input.
     */
    @Test
    void errorLabelTakesNoSpaceWhileHidden() throws Exception {
        assertFalse(callFx(errorLabel::isManaged));
        press("", "");
        assertTrue(callFx(errorLabel::isManaged));
        press("host", "5555");
        assertFalse(callFx(errorLabel::isManaged));
    }

    /**
     * Description: pressing Connect with valid input must not crash when no handler is set.
     * Input: setOnConnect(null), host "192.168.1.20", port "5555", then Connect.
     * Expected: no exception, no error shown, the old handler is not called.
     */
    @Test
    void validInputWithNoHandlerDoesNothing() throws Exception {
        callFx(() -> {
            screen.setOnConnect(null);
            return null;
        });
        press("192.168.1.20", "5555");
        assertFalse(errorVisible());
        assertTrue(connectedHosts.isEmpty());
    }

    /**
     * Description: other code (for example the connection step) can show and clear a message on the screen.
     * Input: showError("Cannot connect to 10.0.0.5:5555"), then clearError().
     * Expected: after showError the label is visible with that text; after clearError it is hidden and empty.
     */
    @Test
    void showErrorAndClearErrorControlTheLabel() throws Exception {
        callFx(() -> {
            screen.showError("Cannot connect to 10.0.0.5:5555");
            return null;
        });
        assertTrue(errorVisible());
        assertEquals("Cannot connect to 10.0.0.5:5555", errorText());
        callFx(() -> {
            screen.clearError();
            return null;
        });
        assertFalse(errorVisible());
        assertEquals("", errorText());
    }

    /**
     * Description: after an input error the user's text is left in the fields so they can correct it.
     * Input: host "my server", port "abc", then Connect.
     * Expected: the fields still contain "my server" and "abc".
     */
    @Test
    void invalidInputKeepsWhatTheUserTyped() throws Exception {
        press("my server", "abc");
        assertEquals("my server", callFx(hostField::getText));
        assertEquals("abc", callFx(portField::getText));
    }

    /**
     * Description: while connecting, the form is locked and the button says "Connecting...", so Connect cannot be pressed twice.
     * Input: setBusy(true).
     * Expected: host field, port field and button are disabled, and the button text is "Connecting...".
     */
    @Test
    void busyLocksTheFormAndShowsConnecting() throws Exception {
        callFx(() -> {
            screen.setBusy(true);
            return null;
        });
        assertTrue(callFx(hostField::isDisabled));
        assertTrue(callFx(portField::isDisabled));
        assertTrue(callFx(connectButton::isDisabled));
        assertEquals("Connecting...", callFx(connectButton::getText));
    }

    /**
     * Description: when the connection attempt ends, the form works again.
     * Input: setBusy(true), then setBusy(false).
     * Expected: host field, port field and button are enabled again, and the button text is "Connect".
     */
    @Test
    void notBusyUnlocksTheForm() throws Exception {
        callFx(() -> {
            screen.setBusy(true);
            screen.setBusy(false);
            return null;
        });
        assertFalse(callFx(hostField::isDisabled));
        assertFalse(callFx(portField::isDisabled));
        assertFalse(callFx(connectButton::isDisabled));
        assertEquals("Connect", callFx(connectButton::getText));
    }

    /**
     * Description: a failed connection can be shown on the screen and the user can try again.
     * Input: setBusy(true), showError("Cannot connect to 10.0.0.5:5555"), setBusy(false), then Connect with host "10.0.0.5" and port "5555".
     * Expected: the error stays visible with that text after setBusy(false), and the handler is called again with "10.0.0.5" and 5555.
     */
    @Test
    void afterAFailedConnectTheUserCanTryAgain() throws Exception {
        callFx(() -> {
            screen.setBusy(true);
            screen.showError("Cannot connect to 10.0.0.5:5555");
            screen.setBusy(false);
            return null;
        });
        assertTrue(errorVisible());
        assertEquals("Cannot connect to 10.0.0.5:5555", errorText());
        press("10.0.0.5", "5555");
        assertEquals(List.of("10.0.0.5"), connectedHosts);
        assertEquals(List.of(5555), connectedPorts);
    }

    private void press(String host, String port) throws Exception {
        callFx(() -> {
            hostField.setText(host);
            portField.setText(port);
            connectButton.fire();
            return null;
        });
    }

    private boolean errorVisible() throws Exception {
        return callFx(errorLabel::isVisible);
    }

    private String errorText() throws Exception {
        return callFx(errorLabel::getText);
    }

    private static <T> T callFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(10, TimeUnit.SECONDS);
    }
}
