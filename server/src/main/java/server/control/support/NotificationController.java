package server.control.support;

import common.entity.resource.Resource;
import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;

import java.util.Objects;

/**
 * Pushes changes to the connected clients after a successful update, so every
 * screen shows the new state without reloading (REQ-17).
 */
public class NotificationController {

    private final ClientBroadcaster broadcaster;

    /** @param broadcaster sends the push (CrisisSyncServer); set up by ServerApp */
    public NotificationController(ClientBroadcaster broadcaster) {
        this.broadcaster = Objects.requireNonNull(broadcaster, "broadcaster");
    }

    /** Sends the changed resource to all clients as a RESOURCE_UPDATED push. */
    public void broadcastResourceUpdate(Resource resource) {
        broadcaster.broadcast(MessageEnvelope.push(MessageType.RESOURCE_UPDATED, resource));
    }
}
