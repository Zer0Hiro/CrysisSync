package ocsfplus.server;

import ocsfplus.client.EnhancedClient;
import ocsfplus.protocol.MessageEnvelope;
import ocsfplus.protocol.ResponseStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.IOException;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CS-77: a connection that fails before the OCSF handshake (a port scan, a port
 * checker, an HTTP request) must not stop the server from accepting clients.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class EnhancedServerRecoveryTest {

    enum TestAction { ECHO }

    private static final int PORT = 5578;

    private final List<Throwable> errors = new CopyOnWriteArrayList<>();
    private final List<String> stops = new CopyOnWriteArrayList<>();
    private EnhancedServer server;

    @BeforeEach
    void startServer() throws Exception {
        server = new EnhancedServer(PORT) {
            {
                registerHandler(TestAction.ECHO, (req, client) -> MessageEnvelope.ok(req, req.payloadAs(String.class)));
            }

            @Override
            protected void onListeningError(Throwable error) {
                errors.add(error);
            }

            @Override
            protected void onServerStopped() {
                stops.add("stopped");
            }
        };
        server.listen();
    }

    @AfterEach
    void stopServer() throws IOException {
        server.close();
    }

    @Test
    void clientStillGetsInAfterAConnectionClosesBeforeTheHandshake() throws Exception {
        new Socket("localhost", PORT).close();

        assertEchoWorks();
        assertEquals(1, errors.size(), "the failed connection is reported once");
        assertTrue(stops.isEmpty(), "a failed connection is not a server stop");
    }

    @Test
    void clientStillGetsInAfterAnHttpRequest() throws Exception {
        try (Socket socket = new Socket("localhost", PORT)) {
            OutputStream out = socket.getOutputStream();
            out.write("GET / HTTP/1.1\r\nHost: localhost\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            out.flush();
        }

        assertEchoWorks();
    }

    @Test
    void serverKeepsListeningAfterRepeatedFailures() throws Exception {
        for (int i = 0; i < 5; i++) {
            new Socket("localhost", PORT).close();
        }

        assertEchoWorks();
        assertTrue(server.isListening());
    }

    @Test
    void closeAfterAFailureStopsTheServerForGood() throws Exception {
        new Socket("localhost", PORT).close();
        server.close();
        Thread.sleep(300);

        assertFalse(server.isListening());
        assertThrows(ConnectException.class, () -> new Socket("localhost", PORT).close());
    }

    private void assertEchoWorks() throws Exception {
        EnhancedClient client = new EnhancedClient("localhost", PORT);
        try {
            client.connect();
            MessageEnvelope response = client.sendRequestSync(TestAction.ECHO, "hello", 3);
            assertEquals(ResponseStatus.OK, response.getStatus());
            assertEquals("hello", response.payloadAs(String.class));
        } finally {
            client.disconnect();
        }
    }
}
