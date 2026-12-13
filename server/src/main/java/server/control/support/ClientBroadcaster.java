package server.control.support;

import ocsfplus.protocol.MessageEnvelope;

/**
 * Sends a server push to the connected clients (Design Pattern: Observer, push to
 * subscribed clients). Implemented by CrisisSyncServer, so server.control.support
 * never depends on CrisisSyncServer.
 * sendToRole (admin-only alerts) is added once the prototype has users (UserRole).
 */
public interface ClientBroadcaster {

    /** Sends the message to every connected client. */
    void broadcast(MessageEnvelope msg);
}
