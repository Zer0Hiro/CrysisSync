package client.control;

import ocsfplus.client.EnhancedClient;

/**
 * The client's OCSF+ connection to the server (class_ecb). The two connection hooks keep
 * EnhancedClient's behaviour (fail the requests still waiting); telling the screens that the
 * server is gone comes with the server requests (CS-69).
 */
public class CrisisSyncClient extends EnhancedClient {

    public CrisisSyncClient(String host, int port) {
        super(host, port);
    }

    @Override
    protected void connectionClosed() {
        super.connectionClosed();
    }

    @Override
    protected void connectionException(Exception exception) {
        super.connectionException(exception);
    }
}
