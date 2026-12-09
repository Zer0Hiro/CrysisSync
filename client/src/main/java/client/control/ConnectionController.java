package client.control;

import ocsf.ocsfplus.client.EnhancedClient;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Opens the connection to the server without blocking the screen.
 * Pure Java (no JavaFX): the caller moves the result back to the JavaFX thread.
 */
public final class ConnectionController {

    /** Creates the client for a host and port. Tests replace it with a stub. */
    @FunctionalInterface
    public interface ClientFactory {
        EnhancedClient create(String host, int port);
    }

    private static final Executor CONNECT_THREADS = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "client-connect");
        thread.setDaemon(true);
        return thread;
    });

    private final ClientFactory clientFactory;

    public ConnectionController() {
        this(EnhancedClient::new);
    }

    public ConnectionController(ClientFactory clientFactory) {
        this.clientFactory = clientFactory;
    }

    /**
     * Connects on a background thread.
     *
     * @return a future of the connected client; it fails with ConnectionFailedException
     *         (inside a CompletionException) when the server cannot be reached
     */
    public CompletableFuture<EnhancedClient> connect(String host, int port) {
        return CompletableFuture.supplyAsync(() -> {
            EnhancedClient client = clientFactory.create(host, port);
            try {
                client.connect();
            } catch (IOException e) {
                throw new ConnectionFailedException(host, port, e);
            }
            return client;
        }, CONNECT_THREADS);
    }

    /** The text to show the user for a failed connect future. */
    public static String errorMessage(Throwable error) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        return cause.getMessage() != null ? cause.getMessage() : "Cannot connect to the server";
    }
}
