package server.control.resource;

import common.entity.resource.Resource;
import common.entity.resource.ResourceStatus;
import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import server.control.support.AuditLogController;
import server.control.support.LogType;
import server.control.support.NotificationController;
import server.dao.ResourceDAO.UpdateResult;
import server.testutil.FakeResourceDAO;
import server.testutil.RecordingBroadcaster;
import server.testutil.RecordingMonitor;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** ResourcePoolController with injected fakes: no MySQL, no sockets. */
class ResourcePoolControllerTest {

    private FakeResourceDAO dao;
    private RecordingMonitor monitor;
    private RecordingBroadcaster broadcaster;
    private ResourcePoolController controller;

    @BeforeEach
    void setUp() {
        dao = FakeResourceDAO.withTask2Equipment();
        monitor = new RecordingMonitor();
        broadcaster = new RecordingBroadcaster();
        controller = new ResourcePoolController(dao,
                new AuditLogController(monitor), new NotificationController(broadcaster));
    }

    @Test
    void findResourcesReturnsAllAndLogsTheSelect() throws SQLException {
        List<Resource> all = controller.findResources(false);

        assertEquals(List.of(101, 102, 103, 104, 105), all.stream().map(Resource::getResourceId).toList());
        assertEquals(List.of(LogType.SELECT), monitor.types());
        assertTrue(monitor.has(LogType.SELECT, "5 rows"));
    }

    @Test
    void findResourcesAvailableOnlyKeepsAvailableItems() throws SQLException {
        List<Resource> available = controller.findResources(true);

        assertEquals(List.of(101, 102, 104), available.stream().map(Resource::getResourceId).toList());
        assertTrue(monitor.has(LogType.SELECT, "3 rows"));
    }

    @Test
    void updateEquipmentWritesThroughTheDaoThenLogsAndBroadcasts() throws SQLException {
        assertEquals(UpdateResult.UPDATED, controller.updateEquipment(103, ResourceStatus.AVAILABLE, 1, 1, "pc-1"));

        assertEquals(List.of(new FakeResourceDAO.UpdateCall(103, ResourceStatus.AVAILABLE, 1)), dao.updates);
        assertEquals(List.of(LogType.LOCK, LogType.UPDATE, LogType.BROADCAST), monitor.types());
        assertTrue(monitor.has(LogType.LOCK, "pc-1 won the lock"));

        assertEquals(1, broadcaster.sent.size());
        MessageEnvelope push = broadcaster.sent.get(0);
        assertTrue(push.isPush());
        assertTrue(push.isAction(MessageType.RESOURCE_UPDATED));
        Resource sent = push.payloadAs(Resource.class);
        assertEquals(103, sent.getResourceId());
        assertEquals(ResourceStatus.AVAILABLE, sent.getStatus());
        assertEquals(1, sent.getStation().getStationId());
    }

    @Test
    void updateOfUnknownItemReturnsNotFoundAndSendsNothing() throws SQLException {
        assertEquals(UpdateResult.NOT_FOUND, controller.updateEquipment(999, ResourceStatus.AVAILABLE, 1, 1, "pc-1"));

        assertTrue(broadcaster.sent.isEmpty());
        assertFalse(monitor.types().contains(LogType.UPDATE));
        assertFalse(monitor.types().contains(LogType.BROADCAST));
    }

    @Test
    void updateBasedOnAnOldVersionIsAConflict() throws SQLException {
        // pc-1 changes 102 first, so pc-2's update, based on version 1, is out of date.
        controller.updateEquipment(102, ResourceStatus.OUT_OF_SERVICE, 2, 1, "pc-1");
        monitor.lines.clear();
        broadcaster.sent.clear();

        assertEquals(UpdateResult.CONFLICT, controller.updateEquipment(102, ResourceStatus.AVAILABLE, 3, 1, "pc-2"));

        assertTrue(broadcaster.sent.isEmpty());
        assertEquals(List.of(LogType.BLOCKED), monitor.types());
        assertTrue(monitor.has(LogType.BLOCKED, "pc-2 blocked"));
        assertEquals(2, controller.findResources(false).stream()
                .filter(r -> r.getResourceId() == 102).findFirst().orElseThrow().getStation().getStationId());
    }

    @Test
    void reservingAnAlreadyReservedItemIsRefusedEvenWithTheCurrentVersion() throws SQLException {
        // 101 is Available: reserve it, then reserve it again with the new version (2).
        assertEquals(UpdateResult.UPDATED, controller.updateEquipment(101, ResourceStatus.RESERVED, 2, 1, "pc-1"));
        assertEquals(UpdateResult.REFUSED, controller.updateEquipment(101, ResourceStatus.RESERVED, 3, 2, "pc-2"));

        assertEquals(2, controller.findResources(false).stream()
                .filter(r -> r.getResourceId() == 101).findFirst().orElseThrow().getStation().getStationId());
        assertEquals(1, broadcaster.sent.size());
    }

    @Test
    void reservingAnOutOfServiceItemIsRefusedNotAConflict() throws SQLException {
        // 103 is OutOfService.
        assertEquals(UpdateResult.REFUSED, controller.updateEquipment(103, ResourceStatus.RESERVED, 2, 1, "pc-1"));

        assertTrue(broadcaster.sent.isEmpty());
        assertEquals(List.of(LogType.INFO), monitor.types());
    }

    @Test
    void reservedItemCanBeMadeAvailableAgain() throws SQLException {
        // 105 is Reserved: releasing it (not reserving it again) goes through.
        assertEquals(UpdateResult.UPDATED, controller.updateEquipment(105, ResourceStatus.AVAILABLE, 4, 1, "pc-1"));
        assertEquals(1, broadcaster.sent.size());
    }

    @Test
    void onlyTheFirstOfTwoReservationsOfTheSameItemWins() throws SQLException {
        assertEquals(UpdateResult.UPDATED, controller.updateEquipment(101, ResourceStatus.RESERVED, 2, 1, "pc-1"));
        assertEquals(UpdateResult.CONFLICT, controller.updateEquipment(101, ResourceStatus.RESERVED, 3, 1, "pc-2"));

        assertEquals(1, broadcaster.sent.size());
        assertTrue(monitor.has(LogType.LOCK, "pc-1 won the lock"));
        assertTrue(monitor.has(LogType.BLOCKED, "pc-2 blocked"));
    }

    @Test
    void databaseErrorPropagatesAndNothingIsBroadcast() {
        SQLException failure = new SQLException("connection refused");
        dao.failWith = failure;

        assertSame(failure, assertThrows(SQLException.class,
                () -> controller.updateEquipment(101, ResourceStatus.RESERVED, 2, 1, "pc-1")));
        assertSame(failure, assertThrows(SQLException.class, () -> controller.findResources(false)));
        assertTrue(broadcaster.sent.isEmpty());
        assertTrue(monitor.lines.isEmpty());
    }

    @Test
    void constructorRejectsMissingCollaborators() {
        AuditLogController audit = new AuditLogController(monitor);
        NotificationController notifications = new NotificationController(broadcaster);

        assertThrows(NullPointerException.class, () -> new ResourcePoolController(null, audit, notifications));
        assertThrows(NullPointerException.class, () -> new ResourcePoolController(dao, null, notifications));
        assertThrows(NullPointerException.class, () -> new ResourcePoolController(dao, audit, null));
    }
}
