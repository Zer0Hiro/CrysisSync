package client.control;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionInputTest {

    /**
     * Description: a host that is missing or only blanks is not allowed.
     * Input: hostError(null), hostError(""), hostError("   ").
     * Expected: each call returns an error message.
     */
    @Test
    void emptyOrBlankHostIsRejected() {
        assertTrue(ConnectionInput.hostError(null).isPresent());
        assertTrue(ConnectionInput.hostError("").isPresent());
        assertTrue(ConnectionInput.hostError("   ").isPresent());
    }

    /**
     * Description: a host with a space inside it is not a valid address.
     * Input: hostError("my server").
     * Expected: an error message.
     */
    @Test
    void hostWithSpacesInsideIsRejected() {
        assertTrue(ConnectionInput.hostError("my server").isPresent());
    }

    /**
     * Description: an IP address or a host name is accepted, and spaces around it are ignored.
     * Input: "192.168.1.20", "crisis-server.lab", "  10.0.0.5  ".
     * Expected: no error message for any of them.
     */
    @Test
    void ipAndHostnameAreAccepted() {
        assertTrue(ConnectionInput.hostError("192.168.1.20").isEmpty());
        assertTrue(ConnectionInput.hostError("crisis-server.lab").isEmpty());
        assertTrue(ConnectionInput.hostError("  10.0.0.5  ").isEmpty());
    }

    /**
     * Description: a port that is missing, not a whole number, or too big for a number is not allowed.
     * Input: null, "", "abc", "80.5", "99999999999".
     * Expected: each call returns an error message.
     */
    @Test
    void emptyOrNonNumericPortIsRejected() {
        assertTrue(ConnectionInput.portError(null).isPresent());
        assertTrue(ConnectionInput.portError("").isPresent());
        assertTrue(ConnectionInput.portError("abc").isPresent());
        assertTrue(ConnectionInput.portError("80.5").isPresent());
        assertTrue(ConnectionInput.portError("99999999999").isPresent());
    }

    /**
     * Description: a port outside 1 to 65535 is not allowed.
     * Input: "0", "-1", "65536".
     * Expected: each call returns an error message.
     */
    @Test
    void portOutsideRangeIsRejected() {
        assertTrue(ConnectionInput.portError("0").isPresent());
        assertTrue(ConnectionInput.portError("-1").isPresent());
        assertTrue(ConnectionInput.portError("65536").isPresent());
    }

    /**
     * Description: a port from 1 to 65535 is accepted, and spaces around it are ignored.
     * Input: "1", "5555", "65535", " 5555 ".
     * Expected: no error message for any of them.
     */
    @Test
    void portInsideRangeIsAccepted() {
        assertTrue(ConnectionInput.portError("1").isEmpty());
        assertTrue(ConnectionInput.portError("5555").isEmpty());
        assertTrue(ConnectionInput.portError("65535").isEmpty());
        assertTrue(ConnectionInput.portError(" 5555 ").isEmpty());
    }

    /**
     * Description: when both fields are bad the host problem is reported first, then the port problem.
     * Input: firstError("", "abc"), firstError("host", "abc"), firstError("host", "5555").
     * Expected: the host message, then the port message, then no message.
     */
    @Test
    void firstErrorReportsHostBeforePort() {
        assertEquals(ConnectionInput.hostError("").get(), ConnectionInput.firstError("", "abc").get());
        assertEquals(ConnectionInput.portError("abc").get(), ConnectionInput.firstError("host", "abc").get());
        assertTrue(ConnectionInput.firstError("host", "5555").isEmpty());
    }

    /**
     * Description: a valid port text is converted to a number with the spaces removed.
     * Input: parsePort(" 5555 ").
     * Expected: the number 5555.
     */
    @Test
    void parsePortTrimsAndConverts() {
        assertEquals(5555, ConnectionInput.parsePort(" 5555 "));
    }
}
