package client.boundary;

import client.control.CrisisSyncClient;
import client.control.LoginClientController;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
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
 * Drives LoginScreen through its controls the way a user would.
 * Needs the JavaFX toolkit, so the tests are skipped when no display is available.
 */
class LoginScreenTest {

    /** Records what the screen asks it to do instead of connecting. */
    private static final class RecordingController extends LoginClientController {
        final List<String> usernames = new ArrayList<>();
        final List<String> passwords = new ArrayList<>();
        final List<String> hosts = new ArrayList<>();
        final List<Integer> ports = new ArrayList<>();

        @Override
        public void login(String username, String password, String host, int port) {
            usernames.add(username);
            passwords.add(password);
            hosts.add(host);
            ports.add(port);
        }
    }

    private RecordingController controller;
    private LoginScreen screen;
    private TextField usernameField;
    private PasswordField passwordField;
    private TextField hostField;
    private TextField portField;
    private Button loginButton;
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

    @BeforeEach
    void buildScreen() throws Exception {
        callFx(() -> {
            controller = new RecordingController();
            screen = new LoginScreen(controller);
            List<Node> textFields = new ArrayList<>(screen.lookupAll(".text-field"));
            usernameField = (TextField) textFields.get(0);
            passwordField = (PasswordField) textFields.get(1);
            hostField = (TextField) textFields.get(2);
            portField = (TextField) textFields.get(3);
            loginButton = (Button) screen.lookup(".button");
            errorLabel = (Label) screen.lookup(".danger");
            return null;
        });
    }

    /**
     * Description: a new screen has the four input fields, a Log in button and no visible error.
     * Input: a freshly created LoginScreen, nothing typed or clicked.
     * Expected: 4 input fields, button text "Log in", error label hidden and empty.
     */
    @Test
    void screenHasFourFieldsButtonAndHiddenErrorLabel() throws Exception {
        assertEquals(4, callFx(() -> screen.lookupAll(".text-field").size()));
        assertEquals("Log in", callFx(loginButton::getText));
        assertFalse(errorVisible());
        assertEquals("", errorText());
    }

    /**
     * Description: the fields start empty and the hint text does not push the user to localhost.
     * Input: a freshly created LoginScreen.
     * Expected: all four texts are "", and the host hint contains neither "localhost" nor "127.0.0.1".
     */
    @Test
    void fieldsStartEmptyAndNothingIsHardCoded() throws Exception {
        assertEquals("", callFx(usernameField::getText));
        assertEquals("", callFx(passwordField::getText));
        assertEquals("", callFx(hostField::getText));
        assertEquals("", callFx(portField::getText));
        String hostHint = callFx(hostField::getPromptText);
        assertFalse(hostHint.toLowerCase().contains("localhost"));
        assertFalse(hostHint.contains("127.0.0.1"));
    }

    /**
     * Description: pressing Enter on the screen should press Log in.
     * Input: a freshly created LoginScreen.
     * Expected: the Log in button is the default button.
     */
    @Test
    void loginIsTheDefaultButton() throws Exception {
        assertTrue(callFx(loginButton::isDefaultButton));
    }

    /**
     * Description: an empty host shows an error and does not log in.
     * Input: host "", port "5555", then Log in.
     * Expected: error label visible with a message, controller not called.
     */
    @Test
    void emptyHostShowsAnErrorAndDoesNotLogIn() throws Exception {
        press("", "5555");
        assertTrue(errorVisible());
        assertFalse(errorText().isBlank());
        assertTrue(controller.hosts.isEmpty());
    }

    /**
     * Description: a host with a space inside shows an error and does not log in.
     * Input: host "my server", port "5555", then Log in.
     * Expected: error label visible, controller not called.
     */
    @Test
    void hostWithSpacesShowsAnErrorAndDoesNotLogIn() throws Exception {
        press("my server", "5555");
        assertTrue(errorVisible());
        assertTrue(controller.hosts.isEmpty());
    }

    /**
     * Description: an empty port shows an error and does not log in.
     * Input: host "192.168.1.20", port "", then Log in.
     * Expected: error label visible, controller not called.
     */
    @Test
    void emptyPortShowsAnErrorAndDoesNotLogIn() throws Exception {
        press("192.168.1.20", "");
        assertTrue(errorVisible());
        assertTrue(controller.hosts.isEmpty());
    }

    /**
     * Description: a port that is not a number shows an error and does not log in.
     * Input: host "192.168.1.20", port "abc", then Log in.
     * Expected: error label visible, controller not called.
     */
    @Test
    void textPortShowsAnErrorAndDoesNotLogIn() throws Exception {
        press("192.168.1.20", "abc");
        assertTrue(errorVisible());
        assertTrue(controller.hosts.isEmpty());
    }

    /**
     * Description: a port outside 1 to 65535 shows an error and does not log in.
     * Input: host "192.168.1.20" with port "0", then again with port "65536", Log in each time.
     * Expected: error label visible after each attempt, controller never called.
     */
    @Test
    void portOutOfRangeShowsAnErrorAndDoesNotLogIn() throws Exception {
        press("192.168.1.20", "0");
        assertTrue(errorVisible());
        press("192.168.1.20", "65536");
        assertTrue(errorVisible());
        assertTrue(controller.hosts.isEmpty());
    }

    /**
     * Description: when both fields are bad, the host problem is the one shown.
     * Input: Log in with host "" and port "", then with host "" and port "5555", then with host "192.168.1.20" and port "".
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
     * Description: valid input is handed to the controller as a host text and a port number.
     * Input: host "192.168.1.20", port "5555", then Log in.
     * Expected: controller.login called once with "192.168.1.20" and 5555, error label hidden.
     */
    @Test
    void validInputCallsTheControllerOnce() throws Exception {
        press("192.168.1.20", "5555");
        assertEquals(List.of("192.168.1.20"), controller.hosts);
        assertEquals(List.of(5555), controller.ports);
        assertFalse(errorVisible());
    }

    /**
     * Description: the user name and password typed on the screen reach the controller.
     * Input: user name " dispatcher ", password " secret ", host "host", port "5555", then Log in.
     * Expected: the controller gets "dispatcher" (spaces removed) and " secret " (password kept as typed).
     */
    @Test
    void userNameAndPasswordReachTheController() throws Exception {
        callFx(() -> {
            usernameField.setText(" dispatcher ");
            passwordField.setText(" secret ");
            return null;
        });
        press("host", "5555");
        assertEquals(List.of("dispatcher"), controller.usernames);
        assertEquals(List.of(" secret "), controller.passwords);
    }

    /**
     * Description: until the server can check them, an empty user name and password do not block logging in.
     * Input: user name and password left empty, host "host", port "5555", then Log in.
     * Expected: controller called with "" and "", no error shown.
     */
    @Test
    void emptyUserNameAndPasswordAreAllowedForNow() throws Exception {
        press("host", "5555");
        assertEquals(List.of(""), controller.usernames);
        assertEquals(List.of(""), controller.passwords);
        assertFalse(errorVisible());
    }

    /**
     * Description: spaces around the host and port are removed before the controller gets them.
     * Input: host "  crisis-server.lab  ", port " 8080 ", then Log in.
     * Expected: controller called with "crisis-server.lab" and 8080.
     */
    @Test
    void controllerGetsHostAndPortWithoutSurroundingSpaces() throws Exception {
        press("  crisis-server.lab  ", " 8080 ");
        assertEquals(List.of("crisis-server.lab"), controller.hosts);
        assertEquals(List.of(8080), controller.ports);
    }

    /**
     * Description: the lowest and highest allowed ports are accepted.
     * Input: host "host" with port "1", then with port "65535", Log in each time.
     * Expected: controller called with ports 1 and 65535, no error shown.
     */
    @Test
    void portLimitsAreAccepted() throws Exception {
        press("host", "1");
        press("host", "65535");
        assertEquals(List.of(1, 65535), controller.ports);
        assertFalse(errorVisible());
    }

    /**
     * Description: an error message goes away once the user fixes the input and tries again.
     * Input: Log in with host "" and port "5555", then with host "192.168.1.20" and port "5555".
     * Expected: error visible after the first attempt; after the second it is hidden and empty, and the controller was called once.
     */
    @Test
    void errorDisappearsAfterACorrectedAttempt() throws Exception {
        press("", "5555");
        assertTrue(errorVisible());
        press("192.168.1.20", "5555");
        assertFalse(errorVisible());
        assertEquals("", errorText());
        assertEquals(1, controller.hosts.size());
    }

    /**
     * Description: a new problem replaces the old error message.
     * Input: Log in with host "" and port "5555", then with host "192.168.1.20" and port "abc".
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
     * Input: a new screen, then Log in with empty fields, then with host "host" and port "5555".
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
     * Description: showLoginError puts the message on the screen.
     * Input: showLoginError("Wrong password").
     * Expected: error label visible with that text.
     */
    @Test
    void showLoginErrorShowsTheMessage() throws Exception {
        callFx(() -> {
            screen.showLoginError("Wrong password");
            return null;
        });
        assertTrue(errorVisible());
        assertEquals("Wrong password", errorText());
    }

    /**
     * Description: a controller reports errors through ClientListener, also from a background thread.
     * Input: showError("Cannot connect to 10.0.0.5:5555") called from the test thread, not the JavaFX thread.
     * Expected: the error label shows that text.
     */
    @Test
    void showErrorWorksFromABackgroundThread() throws Exception {
        screen.showError("Cannot connect to 10.0.0.5:5555");
        assertEquals("Cannot connect to 10.0.0.5:5555", errorText());
        assertTrue(errorVisible());
    }

    /**
     * Description: clearPassword empties only the password field.
     * Input: user name "admin" and password "secret" typed, then clearPassword().
     * Expected: password "" and user name still "admin".
     */
    @Test
    void clearPasswordEmptiesOnlyThePassword() throws Exception {
        callFx(() -> {
            usernameField.setText("admin");
            passwordField.setText("secret");
            screen.clearPassword();
            return null;
        });
        assertEquals("", callFx(passwordField::getText));
        assertEquals("admin", callFx(usernameField::getText));
    }

    /**
     * Description: after an input error the user's text is left in the fields so they can correct it.
     * Input: host "my server", port "abc", then Log in.
     * Expected: the fields still contain "my server" and "abc".
     */
    @Test
    void invalidInputKeepsWhatTheUserTyped() throws Exception {
        press("my server", "abc");
        assertEquals("my server", callFx(hostField::getText));
        assertEquals("abc", callFx(portField::getText));
    }

    /**
     * Description: while connecting, the form is locked and the button says "Connecting...", so it cannot be pressed twice.
     * Input: host "host", port "5555", then Log in, with a controller that has not answered yet.
     * Expected: all four fields and the button are disabled, and the button text is "Connecting...".
     */
    @Test
    void formIsLockedWhileConnecting() throws Exception {
        press("host", "5555");
        assertTrue(callFx(usernameField::isDisabled));
        assertTrue(callFx(passwordField::isDisabled));
        assertTrue(callFx(hostField::isDisabled));
        assertTrue(callFx(portField::isDisabled));
        assertTrue(callFx(loginButton::isDisabled));
        assertEquals("Connecting...", callFx(loginButton::getText));
    }

    /**
     * Description: when connecting fails, the error is shown and the user can try again.
     * Input: Log in with host "host" and port "5555", then showError("Cannot connect to host:5555").
     * Expected: the form is enabled again, button text "Log in", error visible with that text.
     */
    @Test
    void aFailedConnectionUnlocksTheForm() throws Exception {
        press("host", "5555");
        screen.showError("Cannot connect to host:5555");
        assertFalse(callFx(hostField::isDisabled));
        assertFalse(callFx(loginButton::isDisabled));
        assertEquals("Log in", callFx(loginButton::getText));
        assertTrue(errorVisible());
        assertEquals("Cannot connect to host:5555", errorText());
    }

    /**
     * Description: a successful login hands the connection to the app and forgets the password.
     * Input: password "secret", Log in, then onServerResponse with a CrisisSyncClient.
     * Expected: the logged-in handler gets that client once, the password field is empty and the form is enabled.
     */
    @Test
    void successHandsOverTheClientAndClearsThePassword() throws Exception {
        List<CrisisSyncClient> loggedIn = new ArrayList<>();
        CrisisSyncClient client = new CrisisSyncClient("host", 5555);
        callFx(() -> {
            screen.setOnLoggedIn(loggedIn::add);
            passwordField.setText("secret");
            return null;
        });
        press("host", "5555");
        screen.onServerResponse(client);
        assertEquals("", callFx(passwordField::getText));
        assertEquals(List.of(client), loggedIn);
        assertFalse(callFx(loginButton::isDisabled));
    }

    /**
     * Description: a response that is not a connection does not log the user in.
     * Input: onServerResponse("something else").
     * Expected: the logged-in handler is not called.
     */
    @Test
    void otherResponsesAreIgnored() throws Exception {
        List<CrisisSyncClient> loggedIn = new ArrayList<>();
        callFx(() -> {
            screen.setOnLoggedIn(loggedIn::add);
            return null;
        });
        screen.onServerResponse("something else");
        assertTrue(callFx(loggedIn::isEmpty));
    }

    private void press(String host, String port) throws Exception {
        callFx(() -> {
            screen.setBusy(false); // the previous attempt is over
            hostField.setText(host);
            portField.setText(port);
            loginButton.fire();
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
