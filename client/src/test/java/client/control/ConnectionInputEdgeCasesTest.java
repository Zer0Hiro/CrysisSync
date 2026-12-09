package client.control;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionInputEdgeCasesTest {

    /**
     * Description: a host that is missing or made only of blank characters is not allowed.
     * Input: null, "", " ", "   ", tab, newline, a mix of spaces, tabs and newlines.
     * Expected: hostError returns an error message for each one.
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   ", "\t", "\n", " \t \n "})
    void blankHostIsRejected(String host) {
        assertTrue(ConnectionInput.hostError(host).isPresent());
    }

    /**
     * Description: a host with any kind of whitespace inside it is not allowed.
     * Input: "my server", "my[tab]server", "a[newline]b", "10.0.0. 5", " my server ".
     * Expected: hostError returns an error message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"my server", "my\tserver", "a\nb", "10.0.0. 5", " my server "})
    void hostWithWhitespaceInsideIsRejected(String host) {
        assertTrue(ConnectionInput.hostError(host).isPresent());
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
        assertTrue(ConnectionInput.hostError(host).isEmpty());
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
        assertTrue(ConnectionInput.portError(port).isPresent());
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
        assertTrue(ConnectionInput.portError(port).isPresent());
    }

    /**
     * Description: whole numbers outside 1 to 65535 are not allowed, including the extreme int values.
     * Input: "0", "-1", "-5555", "65536", "65537", "100000", "2147483647", "-2147483648".
     * Expected: portError returns an error message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-5555", "65536", "65537", "100000", "2147483647", "-2147483648"})
    void portOutsideRangeIsRejected(String port) {
        assertTrue(ConnectionInput.portError(port).isPresent());
    }

    /**
     * Description: whole numbers from 1 to 65535 are accepted, including both limits.
     * Input: "1", "2", "80", "443", "5555", "8080", "49152", "65534", "65535".
     * Expected: portError returns no message for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"1", "2", "80", "443", "5555", "8080", "49152", "65534", "65535"})
    void portInsideRangeIsAccepted(String port) {
        assertTrue(ConnectionInput.portError(port).isEmpty());
    }

    /**
     * Description: the host message and the port message are different texts, so the user can tell them apart.
     * Input: hostError(""), portError("0").
     * Expected: the two messages are not equal.
     */
    @Test
    void blankHostAndOutOfRangePortGiveDifferentMessages() {
        String hostMessage = ConnectionInput.hostError("").orElseThrow();
        String portMessage = ConnectionInput.portError("0").orElseThrow();
        assertNotEquals(hostMessage, portMessage);
    }

    /**
     * Description: an empty port and an out-of-range port get different messages.
     * Input: portError(""), portError("0").
     * Expected: the two messages are not equal.
     */
    @Test
    void emptyPortMessageDiffersFromOutOfRangeMessage() {
        assertNotEquals(ConnectionInput.portError("").orElseThrow(), ConnectionInput.portError("0").orElseThrow());
    }

    /**
     * Description: the out-of-range message tells the user the allowed limits.
     * Input: portError("65536").
     * Expected: the message contains "1" and "65535".
     */
    @Test
    void rangeMessageStatesTheLimits() {
        String message = ConnectionInput.portError("65536").orElseThrow();
        assertTrue(message.contains(String.valueOf(ConnectionInput.MIN_PORT)));
        assertTrue(message.contains(String.valueOf(ConnectionInput.MAX_PORT)));
    }

    /**
     * Description: the limit constants match the TCP port range.
     * Input: ConnectionInput.MIN_PORT and ConnectionInput.MAX_PORT.
     * Expected: 1 and 65535.
     */
    @Test
    void rangeConstantsAreTheTcpPortRange() {
        assertEquals(1, ConnectionInput.MIN_PORT);
        assertEquals(65535, ConnectionInput.MAX_PORT);
    }

    /**
     * Description: when host and port are both valid there is no error to report.
     * Input: firstError("localhost", "1"), firstError("192.168.1.20", "65535").
     * Expected: no message for either call.
     */
    @Test
    void firstErrorIsEmptyWhenBothAreValid() {
        assertTrue(ConnectionInput.firstError("localhost", "1").isEmpty());
        assertTrue(ConnectionInput.firstError("192.168.1.20", "65535").isEmpty());
    }

    /**
     * Description: when both fields are bad, the host message is the one reported.
     * Input: firstError(null, null), firstError("a b", "0").
     * Expected: the host error message in both cases.
     */
    @Test
    void firstErrorReportsTheHostWhenBothAreBad() {
        assertEquals(ConnectionInput.hostError(null).orElseThrow(), ConnectionInput.firstError(null, null).orElseThrow());
        assertEquals(ConnectionInput.hostError("a b").orElseThrow(), ConnectionInput.firstError("a b", "0").orElseThrow());
    }

    /**
     * Description: when only the port is bad, the port message is the one reported.
     * Input: firstError("host", "65536"), firstError("host", null).
     * Expected: the port error message in both cases.
     */
    @Test
    void firstErrorReportsThePortWhenOnlyThePortIsBad() {
        assertEquals(ConnectionInput.portError("65536").orElseThrow(), ConnectionInput.firstError("host", "65536").orElseThrow());
        assertEquals(ConnectionInput.portError(null).orElseThrow(), ConnectionInput.firstError("host", null).orElseThrow());
    }

    /**
     * Description: parsePort converts the limits correctly and ignores whitespace around the number.
     * Input: "1", "65535", tab + "8080" + newline.
     * Expected: 1, 65535, 8080.
     */
    @Test
    void parsePortHandlesTheLimitsAndSurroundingSpaces() {
        assertEquals(1, ConnectionInput.parsePort("1"));
        assertEquals(65535, ConnectionInput.parsePort("65535"));
        assertEquals(8080, ConnectionInput.parsePort("\t8080\n"));
    }

    /**
     * Description: every port number from 1 to 65535 passes the check and parses back to the same number.
     * Input: every port from 1 to 65535 written as text.
     * Expected: portError returns no message and parsePort returns the same number each time.
     */
    @Test
    void anyPortThatPassesTheCheckCanBeParsed() {
        for (int port = ConnectionInput.MIN_PORT; port <= ConnectionInput.MAX_PORT; port++) {
            String text = String.valueOf(port);
            assertTrue(ConnectionInput.portError(text).isEmpty(), text);
            assertEquals(port, ConnectionInput.parsePort(text));
        }
    }

    /**
     * Description: the numbers right next to the allowed range are rejected.
     * Input: "0" (one below the minimum) and "65536" (one above the maximum).
     * Expected: portError returns an error message for both.
     */
    @Test
    void everyPortJustOutsideTheRangeIsRejected() {
        assertTrue(ConnectionInput.portError(String.valueOf(ConnectionInput.MIN_PORT - 1)).isPresent());
        assertTrue(ConnectionInput.portError(String.valueOf(ConnectionInput.MAX_PORT + 1)).isPresent());
    }
}
