package server.testutil;

import server.control.support.LogType;
import server.control.support.ServerMonitorListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * ServerMonitorListener for tests: records what the server screen would show.
 * Thread-safe, because OCSF calls it from its own threads.
 */
public class RecordingMonitor implements ServerMonitorListener {

    public record Line(LogType type, String text) {
    }

    public record ClientUpdate(String clientId, String ip, String host, ClientStatus status) {
    }

    public final List<Line> lines = new CopyOnWriteArrayList<>();
    public final List<ClientUpdate> clients = new CopyOnWriteArrayList<>();

    @Override
    public void updateClientStatus(String clientId, String ip, String host, ClientStatus status) {
        clients.add(new ClientUpdate(clientId, ip, host, status));
    }

    @Override
    public void appendLog(String entry) {
        appendLog(LogType.INFO, entry);
    }

    @Override
    public void appendLog(LogType type, String entry) {
        lines.add(new Line(type, entry));
    }

    /** The types of the logged lines, in order. */
    public List<LogType> types() {
        return lines.stream().map(Line::type).toList();
    }

    /** True if a line of this type contains the text. */
    public boolean has(LogType type, String text) {
        return lines.stream().anyMatch(l -> l.type() == type && l.text().contains(text));
    }
}
