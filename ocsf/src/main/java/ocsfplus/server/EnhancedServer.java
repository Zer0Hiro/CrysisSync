package ocsfplus.server;

import ocsfplus.protocol.MessageEnvelope;
import ocsf.server.AbstractServer;
import ocsf.server.ConnectionToClient;

import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Upgraded OCSF Server built ON TOP OF AbstractServer (Open-Closed Principle).
 * Features:
 * - Command Dispatcher ({@code Map<action, RequestHandler>}) instead of giant switch-case blocks.
 * - ClientSessionManager for Unicast, Group (Multicast), Broadcast, and automatic disconnect cleanup.
 * - Clean lifecycle hooks (onClientConnected / onClientDisconnected) for domain subclasses.
 * - Exception boundary so one malformed request never crashes the server.
 * - Keeps listening when one connection fails before the OCSF handshake (CS-77).
 */
public abstract class EnhancedServer extends AbstractServer {

    private final Map<String, RequestHandler> handlers = new ConcurrentHashMap<>();
    private final ClientSessionManager sessionManager = new ClientSessionManager();

    /** Wait before listening again, so a failure that repeats at once cannot spin the CPU. */
    private static final long RELISTEN_DELAY_MS = 100;

    /** Set when the accept loop died from an error, cleared by close(). */
    private volatile boolean relistenPending;

    public EnhancedServer(int port) {
        super(port);
    }

    public ClientSessionManager getSessionManager() {
        return sessionManager;
    }

    protected final void registerHandler(Enum<?> action, RequestHandler handler) {
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(handler, "handler must not be null");
        handlers.put(action.name(), handler);
    }

    /** Optional hook for domain subclasses after a client is registered. */
    protected void onClientConnected(String clientId, ConnectionToClient client) {
    }

    /** Optional hook for domain subclasses after a client is disconnected and cleaned up. */
    protected void onClientDisconnected(String clientId, ConnectionToClient client, String reason) {
    }

    /** Optional hook: a connection failed or the accept loop broke. The server listens again unless closed. */
    protected void onListeningError(Throwable error) {
    }

    /** Optional hook for domain subclasses after the server stops listening for good. */
    protected void onServerStopped() {
    }

    /*
     * AbstractServer.run() ends its accept loop on any IOException, including the one
     * ConnectionToClient throws when a client closes before sending the stream header.
     * The server socket stays open, so connections queue up and nobody accepts them.
     * We may not change AbstractServer, so we start a new accept loop from its hooks.
     */
    @Override
    protected final void listeningException(Throwable exception) {
        relistenPending = true;
        onListeningError(exception);
    }

    @Override
    protected final void serverStopped() {
        if (relistenPending && relisten()) {
            return;
        }
        onServerStopped();
    }

    @Override
    protected final void serverClosed() {
        relistenPending = false;
    }

    private boolean relisten() {
        try {
            Thread.sleep(RELISTEN_DELAY_MS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        if (!relistenPending) {
            return false;
        }
        relistenPending = false;
        try {
            listen();
            return true;
        } catch (IOException e) {
            onListeningError(e);
            return false;
        }
    }

    @Override
    protected final void clientConnected(ConnectionToClient client) {
        String clientId = sessionManager.registerClient(client);
        System.out.println("[SERVER] Client connected: " + clientId + " from " + client
                + " (total connected: " + sessionManager.getConnectedCount() + ")");
        onClientConnected(clientId, client);
    }

    @Override
    protected final synchronized void clientDisconnected(ConnectionToClient client) {
        String clientId = sessionManager.getClientId(client);
        sessionManager.unregisterClient(client);
        System.out.println("[SERVER] Client disconnected cleanly: " + clientId
                + " (total connected: " + sessionManager.getConnectedCount() + ")");
        onClientDisconnected(clientId, client, "clean disconnect");
    }

    @Override
    protected final synchronized void clientException(ConnectionToClient client, Throwable exception) {
        String clientId = sessionManager.getClientId(client);
        sessionManager.unregisterClient(client);
        String reason = exception != null ? exception.getMessage() : "connection lost";
        System.out.println("[SERVER] Client connection lost (" + clientId + "): " + reason
                + " (total connected: " + sessionManager.getConnectedCount() + ")");
        onClientDisconnected(clientId, client, reason);
    }

    @Override
    protected final void handleMessageFromClient(Object msg, ConnectionToClient client) {
        if (!(msg instanceof MessageEnvelope request)) {
            sessionManager.sendToClient(client,
                    MessageEnvelope.error(null, "Unsupported payload: expected MessageEnvelope"));
            return;
        }

        RequestHandler handler = handlers.get(request.getAction());
        if (handler == null) {
            sessionManager.sendToClient(client,
                    MessageEnvelope.error(request, "No handler registered for action: " + request.getAction()));
            return;
        }

        try {
            MessageEnvelope response = handler.handle(request, client);
            if (response != null) {
                sessionManager.sendToClient(client, response);
            }
        } catch (Exception ex) {
            System.err.println("[SERVER] Error handling action " + request.getAction() + ": " + ex.getMessage());
            sessionManager.sendToClient(client,
                    MessageEnvelope.error(request, "Server error: " + ex.getMessage()));
        }
    }
}
