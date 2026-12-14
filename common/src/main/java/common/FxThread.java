package common;

import javafx.application.Platform;

/**
 * Screens are called from network and server threads, but JavaFX controls may only be
 * changed on the JavaFX thread. Shared by the client and server screens.
 */
public final class FxThread {

    private FxThread() {
    }

    /** Runs the action at once on the JavaFX thread, otherwise queues it there. */
    public static void run(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
