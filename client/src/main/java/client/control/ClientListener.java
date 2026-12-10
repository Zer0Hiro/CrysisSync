package client.control;

/**
 * Observer (class_ecb): every client screen implements it, and the controllers report
 * through it, so control never depends on boundary. Calls may come from any thread.
 */
public interface ClientListener {

    void onServerResponse(Object response);

    void showError(String message);
}
