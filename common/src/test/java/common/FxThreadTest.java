package common;

import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Needs the JavaFX toolkit, so the tests are skipped when no display is available. */
class FxThreadTest {

    @BeforeAll
    static void startToolkit() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException alreadyStarted) {
            // another test class already started the toolkit
        } catch (Throwable noDisplay) {
            assumeTrue(false, "JavaFX toolkit unavailable: " + noDisplay);
        }
    }

    /**
     * Description: a call from another thread is handed to the JavaFX thread.
     * Input: FxThread.run from the test thread.
     * Expected: the action runs on the JavaFX application thread.
     */
    @Test
    void callFromAnotherThreadRunsOnTheFxThread() throws Exception {
        CompletableFuture<Boolean> onFxThread = new CompletableFuture<>();
        FxThread.run(() -> onFxThread.complete(Platform.isFxApplicationThread()));
        assertTrue(onFxThread.get(10, TimeUnit.SECONDS));
    }

    /**
     * Description: a call already on the JavaFX thread is not put off.
     * Input: FxThread.run from the JavaFX thread.
     * Expected: the action has run when FxThread.run returns.
     */
    @Test
    void callOnTheFxThreadRunsAtOnce() throws Exception {
        CompletableFuture<Boolean> ranAtOnce = new CompletableFuture<>();
        Platform.runLater(() -> {
            AtomicBoolean ran = new AtomicBoolean();
            FxThread.run(() -> ran.set(true));
            ranAtOnce.complete(ran.get());
        });
        assertTrue(ranAtOnce.get(10, TimeUnit.SECONDS));
    }
}
