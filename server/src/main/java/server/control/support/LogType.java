package server.control.support;

/**
 * Kind of a server monitor log line (see ServerMonitorListener).
 */
public enum LogType {
    /** A client sent a request (load, reserve, update). */
    REQUEST,
    /** The server read from the database (SELECT). */
    SELECT,
    /** The server wrote to the database (UPDATE). */
    UPDATE,
    /** A client's update won: the row's version still matched (optimistic locking). */
    WON,
    /** A client's update was blocked: another client changed the row first (conflict). */
    BLOCKED,
    /** The server sent an update to all connected clients. */
    BROADCAST,
    /** Anything else (server started, client connected or disconnected, ...). */
    INFO
}
