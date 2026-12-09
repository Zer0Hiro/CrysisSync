package client.control;

import ocsf.ocsfplus.server.EnhancedServer;

import java.io.IOException;

/**
 * Test helper, not part of the app: a bare server that accepts connections and handles no
 * requests. Run its main (port 5555, or pass another port as the first argument), then
 * connect the client to localhost and that port. Stop it with the red square in IntelliJ.
 * Remove once the real server (CS-21) can be started.
 */
public final class DevServer {

    private DevServer() {
    }

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 5555;
        new EnhancedServer(port) { }.listen();
        System.out.println("Dev server listening on port " + port);
    }
}
