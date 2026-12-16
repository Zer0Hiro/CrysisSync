package client.control;

/**
 * Observer (class_ecb): every client screen implements it, and the controllers report
 * through it, so control never depends on boundary. Calls may come from any thread.
 */
public interface ClientListener {

    void onServerResponse(Object response);

    void showError(String message);

    /** A request was carried out. Screens with no success message can leave this out. */
    default void showSuccess(String message) {
    }

    /** The server refused a request because another client changed the item first. */
    default void showConflict(String message) {
        showError(message);
    }
}
