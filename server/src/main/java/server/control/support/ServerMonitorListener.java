package server.control.support;

/**
 * Observer of the server monitor (Design Pattern: Observer).
 * CrisisSyncServer reports client connects/disconnects and AuditLogController
 * reports requests and lock results through this interface, so server.control
 * never depends on server.boundary. Implemented by ServerMonitorScreen.
 */
public interface ServerMonitorListener {

    /** Status value of a connected client. */
    String CONNECTED = "CONNECTED";

    /** Status value of a client that dropped. */
    String DISCONNECTED = "DISCONNECTED";

    /** Adds the client to the monitor, or updates its status if it is already there. */
    void updateClientStatus(String host, String ip, String status);

    /** Records one plain log line (type INFO). */
    void appendLog(String entry);

    /** Records one log line of the given type (request, lock won, blocked, info). */
    void appendLog(LogType type, String entry);
}
