package server.control.support;

import org.junit.jupiter.api.Test;
import server.testutil.RecordingMonitor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuditLogControllerTest {

    @Test
    void logForwardsTypeAndTextToTheMonitor() {
        RecordingMonitor monitor = new RecordingMonitor();
        AuditLogController auditLog = new AuditLogController(monitor);

        auditLog.log(LogType.UPDATE, "UPDATE Equipment 101");
        auditLog.log(LogType.BROADCAST, "Equipment 101 sent");

        assertEquals(List.of(
                new RecordingMonitor.Line(LogType.UPDATE, "UPDATE Equipment 101"),
                new RecordingMonitor.Line(LogType.BROADCAST, "Equipment 101 sent")), monitor.lines);
    }

    @Test
    void needsAMonitor() {
        assertThrows(NullPointerException.class, () -> new AuditLogController(null));
    }
}
