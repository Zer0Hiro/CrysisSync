package ocsf.ocsfplus.server;

import ocsf.ocsfplus.protocol.MessageEnvelope;
import ocsf.server.ConnectionToClient;

/**
 * Functional interface for the Command Dispatcher pattern inside EnhancedServer.
 */
@FunctionalInterface
public interface RequestHandler {
    MessageEnvelope handle(MessageEnvelope request, ConnectionToClient client) throws Exception;
}
