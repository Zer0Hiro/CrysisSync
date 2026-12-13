package client.control;

import ocsfplus.protocol.MessageEnvelope;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ClientControllerTest {

    private static final class Controller extends ClientController {
        @Override
        public void handleResponse(MessageEnvelope response) {
        }
    }

    private static ClientListener recording(List<String> seen) {
        return new ClientListener() {
            @Override
            public void onServerResponse(Object response) {
                seen.add("response:" + response);
            }

            @Override
            public void showError(String message) {
                seen.add("error:" + message);
            }
        };
    }

    /**
     * Description: every listening screen hears about answers and errors (Observer).
     * Input: two listeners added, then notifyResponse("rows") and notifyError("down").
     * Expected: both listeners receive "response:rows" and then "error:down".
     */
    @Test
    void everyListenerIsNotified() {
        Controller controller = new Controller();
        List<String> first = new ArrayList<>();
        List<String> second = new ArrayList<>();
        controller.addListener(recording(first));
        controller.addListener(recording(second));
        controller.notifyResponse("rows");
        controller.notifyError("down");
        assertEquals(List.of("response:rows", "error:down"), first);
        assertEquals(List.of("response:rows", "error:down"), second);
    }

    /**
     * Description: a controller with no screen listening can still report without failing.
     * Input: notifyResponse("rows") and notifyError("down") with no listeners.
     * Expected: no exception.
     */
    @Test
    void notifyingWithoutListenersDoesNothing() {
        Controller controller = new Controller();
        assertDoesNotThrow(() -> {
            controller.notifyResponse("rows");
            controller.notifyError("down");
        });
    }
}
