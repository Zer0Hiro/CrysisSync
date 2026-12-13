package client.control;

import ocsfplus.client.EnhancedClient;

/**
 * The client's OCSF+ connection to the server (class_ecb). When the connection is lost,
 * EnhancedClient fails the waiting requests, and the controllers report that to their screens.
 */
public class CrisisSyncClient extends EnhancedClient {

    public CrisisSyncClient(String host, int port) {
        super(host, port);
    }
}
