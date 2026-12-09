package client.control;

/** The server could not be reached. The message is meant to be shown to the user. */
public class ConnectionFailedException extends RuntimeException {

    public ConnectionFailedException(String host, int port, Throwable cause) {
        super("Cannot connect to " + host + ":" + port, cause);
    }
}
