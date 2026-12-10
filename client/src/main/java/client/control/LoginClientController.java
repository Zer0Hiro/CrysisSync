package client.control;

import ocsfplus.protocol.MessageEnvelope;

/**
 * Controller of the login screen (class_ecb). It does not connect yet: CS-67 does.
 */
public class LoginClientController extends ClientController {

    public void login(String username, String password, String host, int port) {
        // Connecting comes in CS-67.
    }

    @Override
    public void handleResponse(MessageEnvelope response) {
        // No server replies yet: the LOGIN message comes with CS-21.
    }
}
