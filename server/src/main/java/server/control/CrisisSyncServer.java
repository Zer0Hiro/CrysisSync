package server.control;

import common.entity.resource.Equipment;
import common.protocol.MessageType;
import ocsf.server.ConnectionToClient;
import ocsfplus.protocol.MessageEnvelope;
import ocsfplus.server.EnhancedServer;
import ocsfplus.server.RequestHandler;
import server.control.resource.ResourcePoolController;
import server.control.support.ClientBroadcaster;
import server.control.support.LogType;
import server.control.support.ServerMonitorListener;
import server.control.support.ServerMonitorListener.ClientStatus;
import server.dao.ResourceDAO.UpdateResult;

import java.net.InetAddress;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Objects;

/**
 * The CrisisSync server (OCSF+). Receives every client request, routes it by its
 * MessageType to the server controller, and replies to the requesting client.
 * Reports client connects and disconnects to the server monitor (Observer:
 * ServerMonitorListener). Implements ClientBroadcaster for server pushes.
 * Creates no controllers itself: ServerApp passes them in.
 */
public final class CrisisSyncServer extends EnhancedServer implements RequestHandler, ClientBroadcaster {

    private static final String IP_KEY = "ip";
    private static final String HOST_KEY = "host";

    private final ServerMonitorListener monitor;
    // volatile: set by ServerApp's thread, read by the threads that handle client requests.
    private volatile ResourcePoolController resourcePool;

    /**
     * @param port    port to listen on
     * @param monitor gets client connects/disconnects and request lines (the server screen)
     */
    public CrisisSyncServer(int port, ServerMonitorListener monitor) {
        super(port);
        this.monitor = Objects.requireNonNull(monitor, "monitor");
        registerHandlers();
    }

    /**
     * Sets the controller that handles resource requests. A setter, not a constructor
     * argument, because that controller's NotificationController needs this server
     * as its ClientBroadcaster. Call it before listen().
     */
    public void setResourcePoolController(ResourcePoolController resourcePool) {
        this.resourcePool = Objects.requireNonNull(resourcePool, "resourcePool");
    }

    private void registerHandlers() {
        registerHandler(MessageType.LOAD_RESOURCES, this);
        // The prototype reserves through the update form (Task2 B.3/B.4); MANUAL_RESERVATION
        // of a task's package (sequence diagram 1) comes with the task tables.
        registerHandler(MessageType.UPDATE_EQUIPMENT_STATUS, this);
    }

    /** Runs on a server thread, in parallel with other clients' requests. */
    @Override
    public MessageEnvelope handle(MessageEnvelope request, ConnectionToClient client) {
        monitor.appendLog(LogType.REQUEST, nameOf(client) + ": " + request.getAction());
        try {
            return route(request, client);
        } catch (SQLException e) {
            monitor.appendLog(LogType.INFO, "Database error on " + request.getAction() + ": " + e.getMessage());
            return MessageEnvelope.error(request, "Database error: " + e.getMessage());
        }
    }

    private MessageEnvelope route(MessageEnvelope request, ConnectionToClient client) throws SQLException {
        // Read the volatile field once, so the whole request uses the same controller.
        ResourcePoolController pool = resourcePool;
        if (pool == null) {
            return MessageEnvelope.error(request, "Server is not ready");
        }
        if (request.isAction(MessageType.LOAD_RESOURCES)) {
            Boolean availableOnly = request.getPayload() instanceof Boolean b ? b : Boolean.FALSE;
            return MessageEnvelope.ok(request, new ArrayList<>(pool.findResources(availableOnly)));
        }
        if (request.isAction(MessageType.UPDATE_EQUIPMENT_STATUS)) {
            if (!(request.getPayload() instanceof Equipment edited) || edited.getStation() == null
                    || edited.getStatus() == null) {
                return MessageEnvelope.badRequest(request, "Expected the equipment, with its status and station");
            }
            int id = edited.getResourceId();
            UpdateResult result = pool.updateEquipment(id, edited.getStatus(),
                    edited.getStation().getStationId(), edited.getVersion(), nameOf(client));
            return switch (result) {
                case UPDATED -> MessageEnvelope.ok(request, null);
                case NOT_FOUND -> MessageEnvelope.notFound(request, "No equipment " + id);
                case CONFLICT -> MessageEnvelope.conflict(request, "Equipment " + id
                        + " was changed by another client before your update, so your update was not saved.");
                case REFUSED -> MessageEnvelope.badRequest(request, "Equipment " + id
                        + " is not Available and cannot be reserved.");
            };
        }
        return MessageEnvelope.badRequest(request, "Unsupported action " + request.getAction());
    }

    @Override
    public void broadcast(MessageEnvelope msg) {
        getSessionManager().broadcast(msg);
    }

    // ------------------------------------------------------------------ monitor

    @Override
    protected void onClientConnected(String clientId, ConnectionToClient client) {
        // Kept on the connection: the socket is gone by the time the client disconnects.
        InetAddress address = client.getInetAddress();
        String ip = address == null ? "?" : address.getHostAddress();
        String host = address == null ? "?" : address.getHostName();
        client.setInfo(IP_KEY, ip);
        client.setInfo(HOST_KEY, host);
        monitor.updateClientStatus(clientId, ip, host, ClientStatus.CONNECTED);
        monitor.appendLog(LogType.INFO, clientId + " " + host + " (" + ip + ") connected");
    }

    @Override
    protected void onClientDisconnected(String clientId, ConnectionToClient client, String reason) {
        String ip = String.valueOf(client.getInfo(IP_KEY));
        String host = String.valueOf(client.getInfo(HOST_KEY));
        monitor.updateClientStatus(clientId, ip, host, ClientStatus.DISCONNECTED);
        monitor.appendLog(LogType.INFO, clientId + " " + host + " (" + ip + ") disconnected: " + reason);
    }

    @Override
    protected void serverStarted() {
        monitor.appendLog(LogType.INFO, "Server listening on port " + getPort());
    }

    @Override
    protected void serverStopped() {
        monitor.appendLog(LogType.INFO, "Server stopped listening");
    }

    private static String nameOf(ConnectionToClient client) {
        Object host = client.getInfo(HOST_KEY);
        return host != null ? host.toString() : String.valueOf(client);
    }
}
