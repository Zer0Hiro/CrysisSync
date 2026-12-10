package client.control;

import ocsfplus.protocol.MessageEnvelope;

import java.io.IOException;
import java.util.function.BiFunction;

/**
 * Controller of the login screen (class_ecb).
 */
public class LoginClientController extends ClientController {

    private final BiFunction<String, Integer, CrisisSyncClient> clientFactory;

    public LoginClientController() {
        this(CrisisSyncClient::new);
    }

    /** Tests pass their own factory. */
    public LoginClientController(BiFunction<String, Integer, CrisisSyncClient> clientFactory) {
        this.clientFactory = clientFactory;
    }

    /**
     * Connects on a background thread, so the screen does not freeze. Listeners get the
     * connected CrisisSyncClient through onServerResponse, or "Cannot connect to host:port"
     * through showError. User name and password are not sent yet: LOGIN comes with CS-21.
     */
    public void login(String username, String password, String host, int port) {
        Thread thread = new Thread(() -> {
            CrisisSyncClient client = clientFactory.apply(host, port);
            try {
                client.connect();
            } catch (IOException e) {
                notifyError("Cannot connect to " + host + ":" + port);
                return;
            }
            notifyResponse(client);
        }, "client-login");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void handleResponse(MessageEnvelope response) {
        // No server replies yet: the LOGIN message comes with CS-21.
    }
}
