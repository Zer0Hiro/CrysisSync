package client.control;

import ocsf.ocsfplus.client.EnhancedClient;
import ocsf.ocsfplus.server.EnhancedServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectionControllerTest {

    /** A client that does not touch the network: connect() succeeds, or throws the given error. */
    private static final class StubClient extends EnhancedClient {
        private final IOException failure;
        final AtomicReference<Thread> connectedOn = new AtomicReference<>();

        StubClient(String host, int port, IOException failure) {
            super(host, port);
            this.failure = failure;
        }

        @Override
        public void connect() throws IOException {
            connectedOn.set(Thread.currentThread());
            if (failure != null) {
                throw failure;
            }
        }
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    /**
     * Description: the host and port typed by the user are the ones the client is created with.
     * Input: connect("192.168.1.20", 5555) with a factory that records its arguments.
     * Expected: the factory was called once with "192.168.1.20" and 5555.
     */
    @Test
    void clientIsCreatedWithTheTypedHostAndPort() throws Exception {
        AtomicReference<String> seenHost = new AtomicReference<>();
        AtomicReference<Integer> seenPort = new AtomicReference<>();
        ConnectionController controller = new ConnectionController((host, port) -> {
            seenHost.set(host);
            seenPort.set(port);
            return new StubClient(host, port, null);
        });
        controller.connect("192.168.1.20", 5555).get(5, TimeUnit.SECONDS);
        assertEquals("192.168.1.20", seenHost.get());
        assertEquals(5555, seenPort.get());
    }

    /**
     * Description: a successful connect gives back the client that connected.
     * Input: connect("host", 1) with a factory whose client connects without error.
     * Expected: the future completes with that same client object.
     */
    @Test
    void successGivesBackTheConnectedClient() throws Exception {
        StubClient stub = new StubClient("host", 1, null);
        EnhancedClient result = new ConnectionController((host, port) -> stub).connect("host", 1).get(5, TimeUnit.SECONDS);
        assertSame(stub, result);
    }

    /**
     * Description: connecting happens on a background thread, so the screen does not freeze.
     * Input: connect("host", 1) called from the test thread, with a stub that records its thread.
     * Expected: connect() ran on a thread named "client-connect", not on the calling thread.
     */
    @Test
    void connectRunsOnABackgroundThread() throws Exception {
        StubClient stub = new StubClient("host", 1, null);
        new ConnectionController((host, port) -> stub).connect("host", 1).get(5, TimeUnit.SECONDS);
        assertNotEquals(Thread.currentThread(), stub.connectedOn.get());
        assertEquals("client-connect", stub.connectedOn.get().getName());
    }

    /**
     * Description: when the server cannot be reached the future fails with a message for the user.
     * Input: connect("10.0.0.5", 5555) with a stub whose connect() throws an IOException.
     * Expected: the future fails with a ConnectionFailedException "Cannot connect to 10.0.0.5:5555",
     *           and the IOException is kept as its cause.
     */
    @Test
    void failureGivesACannotConnectMessage() {
        IOException io = new IOException("Connection refused");
        ConnectionController controller = new ConnectionController((host, port) -> new StubClient(host, port, io));
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> controller.connect("10.0.0.5", 5555).get(5, TimeUnit.SECONDS));
        ConnectionFailedException failure = assertInstanceOf(ConnectionFailedException.class, error.getCause());
        assertEquals("Cannot connect to 10.0.0.5:5555", failure.getMessage());
        assertSame(io, failure.getCause());
    }

    /**
     * Description: errorMessage turns a failed future's exception into the text for the error label.
     * Input: a CompletionException wrapping a ConnectionFailedException for "h":1, then a plain RuntimeException("boom"),
     *        then a RuntimeException with no message.
     * Expected: "Cannot connect to h:1", then "boom", then "Cannot connect to the server".
     */
    @Test
    void errorMessageUnwrapsTheFailure() {
        Throwable wrapped = new CompletionException(new ConnectionFailedException("h", 1, new IOException()));
        assertEquals("Cannot connect to h:1", ConnectionController.errorMessage(wrapped));
        assertEquals("boom", ConnectionController.errorMessage(new RuntimeException("boom")));
        assertEquals("Cannot connect to the server", ConnectionController.errorMessage(new RuntimeException()));
    }

    /**
     * Description: connecting to a port where no server is listening fails instead of hanging.
     * Input: connect("127.0.0.1", a port that was just free and has nothing listening) over a real socket.
     * Expected: the future fails within 10 seconds with a ConnectionFailedException "Cannot connect to 127.0.0.1:<port>".
     */
    @Test
    void realSocketWithNoServerFails() throws Exception {
        int port = freePort();
        ExecutionException error = assertThrows(ExecutionException.class,
                () -> new ConnectionController().connect("127.0.0.1", port).get(10, TimeUnit.SECONDS));
        assertInstanceOf(ConnectionFailedException.class, error.getCause());
        assertEquals("Cannot connect to 127.0.0.1:" + port, error.getCause().getMessage());
    }

    /**
     * Description: connecting to a running OCSF+ server works over a real socket, and the client can disconnect.
     * Input: an EnhancedServer listening on a free port, then connect("127.0.0.1", that port).
     * Expected: the returned client reports isConnected() true; after disconnect() it reports false.
     */
    @Test
    void realSocketWithAServerConnects() throws Exception {
        int port = freePort();
        EnhancedServer server = new EnhancedServer(port) { };
        server.listen();
        try {
            EnhancedClient client = new ConnectionController().connect("127.0.0.1", port).get(10, TimeUnit.SECONDS);
            assertTrue(client.isConnected());
            client.disconnect();
            assertFalse(client.isConnected());
        } finally {
            server.close();
        }
    }

    /**
     * Description: the future is not finished before connect() returns control, so the caller can show "Connecting...".
     * Input: connect("host", 1) with a stub that waits for a signal before it connects.
     * Expected: right after the call the future is not done; after the signal it completes.
     */
    @Test
    void futureStaysPendingWhileConnecting() throws Exception {
        CompletableFuture<Void> release = new CompletableFuture<>();
        ConnectionController controller = new ConnectionController((host, port) -> new EnhancedClient(host, port) {
            @Override
            public void connect() throws IOException {
                try {
                    release.get(5, TimeUnit.SECONDS);
                } catch (InterruptedException | ExecutionException | TimeoutException e) {
                    throw new IOException(e);
                }
            }
        });
        CompletableFuture<EnhancedClient> future = controller.connect("host", 1);
        assertFalse(future.isDone());
        release.complete(null);
        future.get(5, TimeUnit.SECONDS);
        assertTrue(future.isDone());
    }
}
