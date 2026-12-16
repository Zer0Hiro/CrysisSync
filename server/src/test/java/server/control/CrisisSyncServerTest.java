package server.control;

import common.entity.resource.Equipment;
import common.entity.resource.EquipmentType;
import common.entity.resource.Resource;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;
import common.protocol.MessageType;
import ocsfplus.client.EnhancedClient;
import ocsfplus.protocol.MessageEnvelope;
import ocsfplus.protocol.ResponseStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import server.control.resource.ResourcePoolController;
import server.control.support.AuditLogController;
import server.control.support.LogType;
import server.control.support.NotificationController;
import server.control.support.ServerMonitorListener.ClientStatus;
import server.testutil.FakeResourceDAO;
import server.testutil.RecordingMonitor;

import java.io.Serializable;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * CrisisSyncServer over real sockets (like OcsfPlusFrameworkTest), wired the way
 * ServerApp wires it, but with a FakeResourceDAO and a RecordingMonitor injected.
 */
class CrisisSyncServerTest {

    private static final int PORT = 5591;
    private static final long TIMEOUT_SECONDS = 5;

    private FakeResourceDAO dao;
    private RecordingMonitor monitor;
    private CrisisSyncServer server;
    private final List<EnhancedClient> clients = new ArrayList<>();

    @BeforeEach
    void startServer() throws Exception {
        dao = FakeResourceDAO.withTask2Equipment();
        monitor = new RecordingMonitor();
        server = new CrisisSyncServer(PORT, monitor);
        server.setResourcePoolController(new ResourcePoolController(dao,
                new AuditLogController(monitor), new NotificationController(server)));
        server.listen();
        waitUntil(() -> monitor.has(LogType.INFO, "listening on port " + PORT), "server started");
    }

    @AfterEach
    void stopServer() throws Exception {
        for (EnhancedClient client : clients) {
            client.disconnect();
        }
        server.close();
    }

    private EnhancedClient connect() throws Exception {
        EnhancedClient client = new EnhancedClient("localhost", PORT);
        client.connect();
        clients.add(client);
        int expected = clients.size();
        waitUntil(() -> monitor.clients.stream().filter(c -> c.status() == ClientStatus.CONNECTED).count() >= expected,
                "client " + expected + " registered");
        return client;
    }

    private static MessageEnvelope send(EnhancedClient client, MessageType type, Serializable payload) throws Exception {
        return client.sendRequestSync(type, payload, TIMEOUT_SECONDS);
    }

    private static Equipment edited(int id, ResourceStatus status, int stationId) {
        return new Equipment(id, EquipmentType.BULLDOZER, status, new Station(stationId), 0, LocalDateTime.now());
    }

    @Test
    void connectAndDisconnectAreReportedToTheMonitor() throws Exception {
        EnhancedClient client = connect();

        RecordingMonitor.ClientUpdate connected = monitor.clients.get(0);
        assertEquals(ClientStatus.CONNECTED, connected.status());
        assertEquals("127.0.0.1", connected.ip());
        assertTrue(monitor.has(LogType.INFO, connected.clientId() + " "));

        client.disconnect();
        waitUntil(() -> monitor.clients.size() == 2, "disconnect reported");
        RecordingMonitor.ClientUpdate disconnected = monitor.clients.get(1);
        assertEquals(new RecordingMonitor.ClientUpdate(connected.clientId(), connected.ip(), connected.host(),
                ClientStatus.DISCONNECTED), disconnected);
    }

    @Test
    void loadResourcesReturnsThePoolAndLogsRequestAndSelect() throws Exception {
        EnhancedClient client = connect();

        MessageEnvelope response = send(client, MessageType.LOAD_RESOURCES, false);

        assertEquals(ResponseStatus.OK, response.getStatus());
        @SuppressWarnings("unchecked")
        List<Resource> items = (List<Resource>) response.getPayload();
        assertEquals(5, items.size());
        assertTrue(monitor.has(LogType.REQUEST, "LOAD_RESOURCES"));
        assertTrue(monitor.has(LogType.SELECT, "5 rows"));
    }

    @Test
    void updateIsSavedAndPushedToEveryClient() throws Exception {
        EnhancedClient writer = connect();
        EnhancedClient other = connect();
        CompletableFuture<MessageEnvelope> pushed = new CompletableFuture<>();
        other.onPush(MessageType.RESOURCE_UPDATED, pushed::complete);

        MessageEnvelope response = send(writer, MessageType.UPDATE_EQUIPMENT_STATUS,
                edited(103, ResourceStatus.AVAILABLE, 1));

        assertEquals(ResponseStatus.OK, response.getStatus());
        assertEquals(List.of(new FakeResourceDAO.UpdateCall(103, ResourceStatus.AVAILABLE, 1)), dao.updates);
        Resource item = pushed.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).payloadAs(Resource.class);
        assertEquals(103, item.getResourceId());
        assertEquals(ResourceStatus.AVAILABLE, item.getStatus());
        assertTrue(monitor.has(LogType.LOCK, "103"));
        assertTrue(monitor.has(LogType.UPDATE, "103"));
        assertTrue(monitor.has(LogType.BROADCAST, "103"));
    }

    @Test
    void updateBasedOnAnOldRowIsAConflictAndNotPushed() throws Exception {
        EnhancedClient first = connect();
        EnhancedClient second = connect();
        assertEquals(ResponseStatus.OK, send(first, MessageType.UPDATE_EQUIPMENT_STATUS,
                edited(102, ResourceStatus.OUT_OF_SERVICE, 2)).getStatus());

        // Still based on version 1, which the first update replaced.
        MessageEnvelope response = send(second, MessageType.UPDATE_EQUIPMENT_STATUS,
                edited(102, ResourceStatus.AVAILABLE, 3));

        assertEquals(ResponseStatus.CONFLICT, response.getStatus());
        assertTrue(response.getErrorMessage().contains("102"));
        assertTrue(monitor.has(LogType.BLOCKED, "102"));
        assertEquals(1, linesOf(LogType.BROADCAST, "102"));
    }

    @Test
    void reservingAnOutOfServiceItemIsABadRequestNotAConflict() throws Exception {
        // 103 is OutOfService.
        MessageEnvelope response = send(connect(), MessageType.UPDATE_EQUIPMENT_STATUS,
                edited(103, ResourceStatus.RESERVED, 2));

        assertEquals(ResponseStatus.BAD_REQUEST, response.getStatus());
        assertTrue(response.getErrorMessage().contains("not Available"));
        assertFalse(monitor.has(LogType.BLOCKED, "103"));
        assertFalse(monitor.has(LogType.BROADCAST, "103"));
    }

    @Test
    void updateOfUnknownItemIsNotFound() throws Exception {
        MessageEnvelope response = send(connect(), MessageType.UPDATE_EQUIPMENT_STATUS,
                edited(999, ResourceStatus.AVAILABLE, 1));

        assertEquals(ResponseStatus.NOT_FOUND, response.getStatus());
    }

    @Test
    void updateWithoutEquipmentPayloadIsABadRequest() throws Exception {
        MessageEnvelope response = send(connect(), MessageType.UPDATE_EQUIPMENT_STATUS, "103");

        assertEquals(ResponseStatus.BAD_REQUEST, response.getStatus());
        assertTrue(dao.updates.isEmpty());
    }

    @Test
    void reservationIsSavedAndPushedToEveryClient() throws Exception {
        EnhancedClient dispatcher = connect();
        EnhancedClient other = connect();
        CompletableFuture<MessageEnvelope> pushed = new CompletableFuture<>();
        other.onPush(MessageType.RESOURCE_UPDATED, pushed::complete);

        MessageEnvelope response = send(dispatcher, MessageType.UPDATE_EQUIPMENT_STATUS,
                edited(101, ResourceStatus.RESERVED, 2));

        assertEquals(ResponseStatus.OK, response.getStatus());
        assertEquals(List.of(new FakeResourceDAO.UpdateCall(101, ResourceStatus.RESERVED, 2)), dao.updates);
        Equipment item = pushed.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).payloadAs(Equipment.class);
        assertEquals(ResourceStatus.RESERVED, item.getStatus());
        assertEquals(2, item.getVersion());
        assertTrue(monitor.has(LogType.LOCK, "101"));
        assertTrue(monitor.has(LogType.BROADCAST, "101"));
    }

    /**
     * Description: three clients reserve item 101 at the same moment (Task2 B.3 race condition).
     * Expected: one OK and two CONFLICT replies; the monitor shows one LOCK and two BLOCKED lines.
     */
    @Test
    void onlyOneOfThreeSimultaneousReservationsWins() throws Exception {
        List<EnhancedClient> dispatchers = List.of(connect(), connect(), connect());
        CountDownLatch start = new CountDownLatch(1);
        List<CompletableFuture<MessageEnvelope>> replies = new ArrayList<>();
        int station = 2;
        for (EnhancedClient dispatcher : dispatchers) {
            Equipment item = edited(101, ResourceStatus.RESERVED, station++);
            replies.add(CompletableFuture.supplyAsync(() -> {
                try {
                    start.await();
                    return send(dispatcher, MessageType.UPDATE_EQUIPMENT_STATUS, item);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }));
        }
        start.countDown();

        List<ResponseStatus> statuses = new ArrayList<>();
        for (CompletableFuture<MessageEnvelope> reply : replies) {
            statuses.add(reply.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).getStatus());
        }
        assertEquals(1, statuses.stream().filter(s -> s == ResponseStatus.OK).count());
        assertEquals(2, statuses.stream().filter(s -> s == ResponseStatus.CONFLICT).count());
        assertEquals(1, linesOf(LogType.LOCK, "101"));
        assertEquals(2, linesOf(LogType.BLOCKED, "101"));
    }

    private long linesOf(LogType type, String text) {
        return monitor.lines.stream().filter(l -> l.type() == type && l.text().contains(text)).count();
    }

    @Test
    void databaseErrorReturnsErrorAndIsLogged() throws Exception {
        dao.failWith = new SQLException("Communications link failure");

        MessageEnvelope response = send(connect(), MessageType.LOAD_RESOURCES, false);

        assertEquals(ResponseStatus.ERROR, response.getStatus());
        assertTrue(response.getErrorMessage().contains("Communications link failure"));
        assertTrue(monitor.has(LogType.INFO, "Database error"));
    }

    private static void waitUntil(BooleanSupplier condition, String what) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (!condition.getAsBoolean()) {
            if (System.nanoTime() > deadline) {
                fail("Timed out waiting for: " + what);
            }
            Thread.sleep(20);
        }
    }
}
