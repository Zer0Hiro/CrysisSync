package server.testutil;

import ocsfplus.protocol.MessageEnvelope;
import server.control.support.ClientBroadcaster;

import java.util.ArrayList;
import java.util.List;

/** ClientBroadcaster for tests: keeps the pushes instead of sending them. */
public class RecordingBroadcaster implements ClientBroadcaster {

    public final List<MessageEnvelope> sent = new ArrayList<>();

    @Override
    public void broadcast(MessageEnvelope msg) {
        sent.add(msg);
    }
}
