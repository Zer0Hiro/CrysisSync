package client.control;

import ocsfplus.protocol.MessageEnvelope;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Base of the client controllers (class_ecb). Keeps the listening screens and tells them
 * about answers and errors. sendRequest and subscribe are added once the server protocol
 * (CS-21) creates common.protocol.MessageType.
 */
public abstract class ClientController {

    private final List<ClientListener> listeners = new CopyOnWriteArrayList<>();

    public void addListener(ClientListener listener) {
        listeners.add(listener);
    }

    public abstract void handleResponse(MessageEnvelope response);

    protected void notifyResponse(Object response) {
        listeners.forEach(listener -> listener.onServerResponse(response));
    }

    protected void notifyError(String message) {
        listeners.forEach(listener -> listener.showError(message));
    }
}
