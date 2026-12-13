package server.control.support;

import java.util.Objects;

/**
 * Records what the server did. For the prototype it writes to the server monitor
 * (through ServerMonitorListener), so the operator sees every query and update.
 * Saving entries to the database (record + EventDAO) needs the User and Event
 * tables, which the prototype schema does not have yet.
 */
public class AuditLogController {

    private final ServerMonitorListener monitor;

    /** @param monitor where log lines go (the server screen); set up by ServerApp */
    public AuditLogController(ServerMonitorListener monitor) {
        this.monitor = Objects.requireNonNull(monitor, "monitor");
    }

    /** Records one line of the given type. */
    public void log(LogType type, String entry) {
        monitor.appendLog(type, entry);
    }
}
