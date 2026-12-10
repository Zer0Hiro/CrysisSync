package client.control;

import ocsfplus.server.EnhancedServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginClientControllerTest {

    /** A client that does not touch the network: connect() succeeds, or throws the given error. */
    private static final class StubClient extends CrisisSyncClient {
        private final IOException failure;
        final AtomicReference<Thread> connectedOn = new AtomicReference<>();

        StubClient(IOException failure) {
            super("stub", 1);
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

    /** Collects what the controller reports. */
    private static final class Screen implements ClientListener {
        final BlockingQueue<Object> reports = new LinkedBlockingQueue<>();

        @Override
        public void onServerResponse(Object response) {
            reports.add(response);
        }

        @Override
        public void showError(String message) {
            reports.add("error: " + message);
        }

        Object next() throws InterruptedException {
            return reports.poll(10, TimeUnit.SECONDS);
        }
    }

    private static Screen listenTo(LoginClientController controller) {
        Screen screen = new Screen();
        controller.addListener(screen);
        return screen;
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    /**
     * Description: the host and port typed by the user are the ones the connection is made with.
     * Input: login("user", "pw", "192.168.1.20", 5555) with a factory that records its arguments.
     * Expected: the factory was called with "192.168.1.20" and 5555.
     */
    @Test
    void connectionUsesTheTypedHostAndPort() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        LoginClientController controller = new LoginClientController((host, port) -> {
            seen.set(host + ":" + port);
            return new StubClient(null);
        });
        Screen screen = listenTo(controller);
        controller.login("user", "pw", "192.168.1.20", 5555);
        screen.next();
        assertEquals("192.168.1.20:5555", seen.get());
    }

    /**
     * Description: after a successful connect the screen receives the connection.
     * Input: login with a factory whose client connects without error.
     * Expected: onServerResponse gets that same client, and nothing else is reported.
     */
    @Test
    void successReportsTheConnectedClient() throws Exception {
        StubClient stub = new StubClient(null);
        LoginClientController controller = new LoginClientController((host, port) -> stub);
        Screen screen = listenTo(controller);
        controller.login("user", "pw", "host", 1);
        assertSame(stub, screen.next());
        assertNull(screen.reports.poll());
    }

    /**
     * Description: when the server cannot be reached the screen is told why.
     * Input: login("user", "pw", "10.0.0.5", 5555) with a client whose connect() throws an IOException.
     * Expected: showError("Cannot connect to 10.0.0.5:5555") and no response.
     */
    @Test
    void failureReportsCannotConnect() throws Exception {
        LoginClientController controller =
                new LoginClientController((host, port) -> new StubClient(new IOException("refused")));
        Screen screen = listenTo(controller);
        controller.login("user", "pw", "10.0.0.5", 5555);
        assertEquals("error: Cannot connect to 10.0.0.5:5555", screen.next());
        assertNull(screen.reports.poll());
    }

    /**
     * Description: connecting happens on a background thread, so the screen does not freeze.
     * Input: login called from the test thread, with a stub that records the thread connect() runs on.
     * Expected: connect() ran on a thread named "client-login", not on the calling thread.
     */
    @Test
    void connectRunsOnABackgroundThread() throws Exception {
        StubClient stub = new StubClient(null);
        LoginClientController controller = new LoginClientController((host, port) -> stub);
        Screen screen = listenTo(controller);
        controller.login("user", "pw", "host", 1);
        screen.next();
        assertNotEquals(Thread.currentThread(), stub.connectedOn.get());
        assertEquals("client-login", stub.connectedOn.get().getName());
    }

    /**
     * Description: login returns right away while the connection is still being made.
     * Input: login with a client whose connect() waits for a signal.
     * Expected: login has returned and nothing is reported yet; after the signal the response arrives.
     */
    @Test
    void loginDoesNotWaitForTheConnection() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        LoginClientController controller = new LoginClientController((host, port) -> new CrisisSyncClient(host, port) {
            @Override
            public void connect() throws IOException {
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    throw new IOException(e);
                }
            }
        });
        Screen screen = listenTo(controller);
        controller.login("user", "pw", "host", 1);
        assertNull(screen.reports.poll());
        release.countDown();
        assertInstanceOf(CrisisSyncClient.class, screen.next());
    }

    /**
     * Description: connecting to a port where no server listens is reported as an error, over a real socket.
     * Input: login to "127.0.0.1" and a free port with nothing listening.
     * Expected: showError("Cannot connect to 127.0.0.1:<port>") within 10 seconds.
     */
    @Test
    void realSocketWithNoServerFails() throws Exception {
        int port = freePort();
        LoginClientController controller = new LoginClientController();
        Screen screen = listenTo(controller);
        controller.login("user", "pw", "127.0.0.1", port);
        assertEquals("error: Cannot connect to 127.0.0.1:" + port, screen.next());
    }

    /**
     * Description: connecting to a running OCSF+ server works over a real socket, and the client can disconnect.
     * Input: an EnhancedServer on a free port, then login to "127.0.0.1" and that port.
     * Expected: the reported CrisisSyncClient is connected; after disconnect() it is not.
     */
    @Test
    void realSocketWithAServerConnects() throws Exception {
        int port = freePort();
        EnhancedServer server = new EnhancedServer(port) { };
        server.listen();
        try {
            LoginClientController controller = new LoginClientController();
            Screen screen = listenTo(controller);
            controller.login("user", "pw", "127.0.0.1", port);
            CrisisSyncClient client = assertInstanceOf(CrisisSyncClient.class, screen.next());
            assertTrue(client.isConnected());
            client.disconnect();
            assertFalse(client.isConnected());
        } finally {
            server.close();
        }
    }
}
