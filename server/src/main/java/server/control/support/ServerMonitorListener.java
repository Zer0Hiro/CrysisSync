package server.control.support;

/**
 * Observer of the server monitor (Design Pattern: Observer).
 * CrisisSyncServer reports client connects/disconnects and AuditLogController
 * reports requests and lock results through this interface, so server.control
 * never depends on server.boundary. Implemented by ServerMonitorScreen.
 */
public interface ServerMonitorListener {

    /** Connection state of a client, shown in the monitor's clients table. */
    enum ClientStatus {
        /** The client is connected. */
        CONNECTED,
        /** The client dropped or logged out. */
        DISCONNECTED
    }

    /**
     * Adds the client to the monitor, or updates its status if it is already there.
     *
     * @param clientId the OCSF+ client id (ClientSessionManager), unique per connection,
     *                 so several clients on one PC get separate rows
     * @param ip       the client's IP address
     * @param host     the client's host name
     * @param status   CONNECTED or DISCONNECTED
     */
    void updateClientStatus(String clientId, String ip, String host, ClientStatus status);

    /** Records one plain log line (type INFO). */
    void appendLog(String entry);

    /** Records one log line of the given type (request, update won, blocked, info). */
    void appendLog(LogType type, String entry);
}
