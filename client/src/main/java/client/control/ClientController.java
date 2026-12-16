package client.control;

import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;

import java.io.Serializable;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Base of the client controllers (class_ecb). Sends requests through CrisisSyncClient, passes
 * replies and pushes to handleResponse, and tells the listening screens about the result.
 */
public abstract class ClientController {

    // Copy-on-write: notify* walks this list on the network thread while screens may still
    // register on the JavaFX thread.
    private final List<ClientListener> listeners = new CopyOnWriteArrayList<>();
    private final CrisisSyncClient client;

    /** For the login screen's controller, which has no connection yet. */
    protected ClientController() {
        this.client = null;
    }

    protected ClientController(CrisisSyncClient client) {
        this.client = client;
        // A dead connection is reported at once, not on the next request. The client keeps one
        // callback, so the newest controller, the one behind the screen on display, gets it.
        client.setOnDisconnected(reason -> notifyError("Disconnected: " + reason));
    }

    public void addListener(ClientListener listener) {
        listeners.add(listener);
    }

    /**
     * Sends one request. The reply reaches handleResponse, usually on the network thread, and
     * then completes the returned future. A lost connection completes it exceptionally.
     */
    protected CompletableFuture<MessageEnvelope> sendRequest(MessageType type, Serializable payload) {
        return client.sendRequest(type, payload).whenComplete((response, failure) -> {
            if (failure != null) {
                notifyError("Cannot reach the server.");
            } else {
                handleResponse(response);
            }
        });
    }

    /** Server pushes of this type reach handleResponse too. */
    public void subscribe(MessageType type) {
        client.onPush(type, this::handleResponse);
    }

    public abstract void handleResponse(MessageEnvelope response);

    protected void notifyResponse(Object response) {
        listeners.forEach(listener -> listener.onServerResponse(response));
    }

    protected void notifyError(String message) {
        listeners.forEach(listener -> listener.showError(message));
    }

    protected void notifySuccess(String message) {
        listeners.forEach(listener -> listener.showSuccess(message));
    }

    protected void notifyConflict(String message) {
        listeners.forEach(listener -> listener.showConflict(message));
    }
}
