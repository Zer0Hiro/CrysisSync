package client.boundary;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginScreenInputEdgeCasesTest {

    /**
     * Description: a host that is missing or made only of blank characters is not allowed.
     * Input: null, "", " ", "   ", tab, newline, a mix of spaces, tabs and newlines.
     * Expected: hostError returns an error message for each one.
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n", " \t \n "})
    void blankHostIsRejected(String host) {
        assertTrue(LoginScreen.hostError(host).isPresent());
    }

    /**
     * Description: a host with any kind of whitespace inside it is not allowed.
     * Input: "my server", "my[tab]server", "a[newline]b", "10.0.0. 5", " my server ".
     * Expected: hostError returns an error message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"my server", "my\tserver", "a\nb", "10.0.0. 5", " my server "})
    void hostWithWhitespaceInsideIsRejected(String host) {
        assertTrue(LoginScreen.hostError(host).isPresent());
    }

    /**
     * Description: host names, IPv4 and IPv6 addresses are all accepted, and edge whitespace is ignored.
     * Input: "localhost", "127.0.0.1", "192.168.1.20", "10.0.0.5", "crisis-server.lab", "server_1",
     *        "::1", "2001:db8::1", tab + "server" + newline.
     * Expected: hostError returns no message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"localhost", "127.0.0.1", "192.168.1.20", "10.0.0.5", "crisis-server.lab",
            "server_1", "::1", "2001:db8::1", "\tserver\n"})
    void validHostIsAccepted(String host) {
        assertTrue(LoginScreen.hostError(host).isEmpty());
    }

    /**
     * Description: a port that is missing or made only of blank characters is not allowed.
     * Input: null, "", " ", tab.
     * Expected: portError returns an error message for each one.
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankPortIsRejected(String port) {
        assertTrue(LoginScreen.portError(port).isPresent());
    }

    /**
     * Description: a port that is not a plain whole number, or too big to be a number, is not allowed.
     * Input: "abc", "80a", "a80", "55 55", "1e3", "0x50", "80.0", "80,5", "-", "--5",
     *        "99999999999", "-99999999999".
     * Expected: portError returns an error message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"abc", "80a", "a80", "55 55", "1e3", "0x50", "80.0", "80,5", "-", "--5",
            "99999999999", "-99999999999"})
    void nonNumericOrHugePortIsRejected(String port) {
        assertTrue(LoginScreen.portError(port).isPresent());
    }

    /**
     * Description: whole numbers outside 1 to 65535 are not allowed, including the extreme int values.
     * Input: "0", "-1", "-5555", "65536", "65537", "100000", "2147483647", "-2147483648".
     * Expected: portError returns an error message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-5555", "65536", "65537", "100000", "2147483647", "-2147483648"})
    void portOutsideRangeIsRejected(String port) {
        assertTrue(LoginScreen.portError(port).isPresent());
    }

    /**
     * Description: whole numbers from 1 to 65535 are accepted, including both limits.
     * Input: "1", "2", "80", "443", "5555", "8080", "49152", "65534", "65535".
     * Expected: portError returns no message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"1", "2", "80", "443", "5555", "8080", "49152", "65534", "65535"})
    void portInsideRangeIsAccepted(String port) {
        assertTrue(LoginScreen.portError(port).isEmpty());
    }

    /**
     * Description: the host message and the port message are different texts, so the user can tell them apart.
     * Input: hostError(""), portError("0").
     * Expected: the two messages are not equal.
     */
    @Test
    void blankHostAndOutOfRangePortGiveDifferentMessages() {
        String hostMessage = LoginScreen.hostError("").orElseThrow();
        String portMessage = LoginScreen.portError("0").orElseThrow();
        assertNotEquals(hostMessage, portMessage);
    }

    /**
     * Description: an empty port and an out-of-range port get different messages.
     * Input: portError(""), portError("0").
     * Expected: the two messages are not equal.
     */
    @Test
    void emptyPortMessageDiffersFromOutOfRangeMessage() {
        assertNotEquals(LoginScreen.portError("").orElseThrow(), LoginScreen.portError("0").orElseThrow());
    }

    /**
     * Description: the out-of-range message tells the user the allowed limits.
     * Input: portError("65536").
     * Expected: the message contains "1" and "65535".
     */
    @Test
    void rangeMessageStatesTheLimits() {
        String message = LoginScreen.portError("65536").orElseThrow();
        assertTrue(message.contains(String.valueOf(LoginScreen.MIN_PORT)));
        assertTrue(message.contains(String.valueOf(LoginScreen.MAX_PORT)));
    }

    /**
     * Description: the limit constants match the TCP port range.
     * Input: LoginScreen.MIN_PORT and LoginScreen.MAX_PORT.
     * Expected: 1 and 65535.
     */
    @Test
    void rangeConstantsAreTheTcpPortRange() {
        assertEquals(1, LoginScreen.MIN_PORT);
        assertEquals(65535, LoginScreen.MAX_PORT);
    }

    /**
     * Description: when host and port are both valid there is no error to report.
     * Input: firstError("localhost", "1"), firstError("192.168.1.20", "65535").
     * Expected: no message for either call.
     */
    @Test
    void firstErrorIsEmptyWhenBothAreValid() {
        assertTrue(LoginScreen.firstError("localhost", "1").isEmpty());
        assertTrue(LoginScreen.firstError("192.168.1.20", "65535").isEmpty());
    }

    /**
     * Description: when both fields are bad, the host message is the one reported.
     * Input: firstError(null, null), firstError("a b", "0").
     * Expected: the host error message in both cases.
     */
    @Test
    void firstErrorReportsTheHostWhenBothAreBad() {
        assertEquals(LoginScreen.hostError(null).orElseThrow(), LoginScreen.firstError(null, null).orElseThrow());
        assertEquals(LoginScreen.hostError("a b").orElseThrow(), LoginScreen.firstError("a b", "0").orElseThrow());
    }

    /**
     * Description: when only the port is bad, the port message is the one reported.
     * Input: firstError("host", "65536"), firstError("host", null).
     * Expected: the port error message in both cases.
     */
    @Test
    void firstErrorReportsThePortWhenOnlyThePortIsBad() {
        assertEquals(LoginScreen.portError("65536").orElseThrow(), LoginScreen.firstError("host", "65536").orElseThrow());
        assertEquals(LoginScreen.portError(null).orElseThrow(), LoginScreen.firstError("host", null).orElseThrow());
    }

    /**
     * Description: parsePort converts the limits correctly and ignores whitespace around the number.
     * Input: "1", "65535", tab + "8080" + newline.
     * Expected: 1, 65535, 8080.
     */
    @Test
    void parsePortHandlesTheLimitsAndSurroundingSpaces() {
        assertEquals(1, LoginScreen.parsePort("1"));
        assertEquals(65535, LoginScreen.parsePort("65535"));
        assertEquals(8080, LoginScreen.parsePort("\t8080\n"));
    }

    /**
     * Description: every port number from 1 to 65535 passes the check and parses back to the same number.
     * Input: every port from 1 to 65535 written as text.
     * Expected: portError returns no message and parsePort returns the same number each time.
     */
    @Test
    void anyPortThatPassesTheCheckCanBeParsed() {
        for (int port = LoginScreen.MIN_PORT; port <= LoginScreen.MAX_PORT; port++) {
            String text = String.valueOf(port);
            assertTrue(LoginScreen.portError(text).isEmpty(), text);
            assertEquals(port, LoginScreen.parsePort(text));
        }
    }

    /**
     * Description: the numbers right next to the allowed range are rejected.
     * Input: "0" (one below the minimum) and "65536" (one above the maximum).
     * Expected: portError returns an error message for both.
     */
    @Test
    void everyPortJustOutsideTheRangeIsRejected() {
        assertTrue(LoginScreen.portError(String.valueOf(LoginScreen.MIN_PORT - 1)).isPresent());
        assertTrue(LoginScreen.portError(String.valueOf(LoginScreen.MAX_PORT + 1)).isPresent());
    }
}
