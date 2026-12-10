package client.control;

import ocsfplus.client.EnhancedClient;

/**
 * The client's OCSF+ connection to the server (class_ecb). EnhancedClient already handles
 * a lost connection; CS-69 overrides that if the screens need to react.
 */
public class CrisisSyncClient extends EnhancedClient {

    public CrisisSyncClient(String host, int port) {
        super(host, port);
    }
}
