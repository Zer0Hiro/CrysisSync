package client.control;

import common.entity.resource.Equipment;
import common.entity.resource.EquipmentType;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;
import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcePoolClientControllerTest {

    private static final String SEEDED = "2026-12-09 10:00";

    private FakeServerClient server;
    private ResourcePoolClientController controller;
    private final List<List<?>> responses = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final List<String> successes = new ArrayList<>();
    private final List<String> conflicts = new ArrayList<>();

    @BeforeEach
    void createController() {
        server = new FakeServerClient();
        controller = new ResourcePoolClientController(server);
        controller.addListener(new ClientListener() {
            @Override
            public void onServerResponse(Object response) {
                responses.add((List<?>) response);
            }

            @Override
            public void showError(String message) {
                errors.add(message);
            }

            @Override
            public void showSuccess(String message) {
                successes.add(message);
            }

            @Override
            public void showConflict(String message) {
                conflicts.add(message);
            }
        });
    }

    private static String row(int id, String type, String status, int station, int hours) {
        return String.join(ResourcePoolClientController.COLUMN_SEPARATOR,
                String.valueOf(id), type, status, String.valueOf(station), String.valueOf(hours), SEEDED);
    }

    private List<?> latest() {
        return responses.getLast();
    }

    /**
     * Description: loading asks the server for the whole pool, not only the available items.
     * Input: loadPool().
     * Expected: one LOAD_RESOURCES request with the payload false.
     */
    @Test
    void loadPoolAsksForTheWholePool() {
        controller.loadPool();
        assertEquals(List.of(new FakeServerClient.Request("LOAD_RESOURCES", Boolean.FALSE)), server.requests());
    }

    /**
     * Description: the rows on the screen are the ones the server sent.
     * Input: loadPool() against a server holding the 5 rows of sql/crisissync_proto.sql.
     * Expected: one response with rows 101 to 105, in the assignment's spelling, tab separated.
     */
    @Test
    void loadPoolReportsTheServerRows() {
        controller.loadPool();
        assertEquals(1, responses.size());
        assertEquals(List.of(
                row(101, "Ambulance", "Available", 1, 420),
                row(102, "FireTruck", "Available", 1, 890),
                row(103, "Bulldozer", "OutOfService", 2, 1540),
                row(104, "DecontaminationTent", "Available", 3, 110),
                row(105, "Generator", "Reserved", 2, 630)), latest());
    }

    /**
     * Description: one request carries the new status and the new station together.
     * Input: loadPool(), then updateEquipmentStatus(101, "Reserved", 4).
     * Expected: an UPDATE_EQUIPMENT_STATUS request with item 101, RESERVED, station 4, same type and hours.
     */
    @Test
    void updateSendsStatusAndStationTogether() {
        controller.loadPool();
        controller.updateEquipmentStatus(101, "Reserved", 4);
        FakeServerClient.Request sent = server.requests().getLast();
        assertEquals("UPDATE_EQUIPMENT_STATUS", sent.action());
        Equipment item = (Equipment) sent.payload();
        assertEquals(101, item.getResourceId());
        assertEquals(ResourceStatus.RESERVED, item.getStatus());
        assertEquals(4, item.getStation().getStationId());
        assertEquals(EquipmentType.AMBULANCE, item.getType());
        assertEquals(420, item.getEngineHours());
    }

    /**
     * Description: after a successful update the pushed row replaces the old one.
     * Input: loadPool(), then updateEquipmentStatus(101, "Reserved", 4).
     * Expected: two responses; the last shows row 101 Reserved at station 4, and no error.
     */
    @Test
    void successfulUpdateShowsThePushedRow() {
        controller.loadPool();
        controller.updateEquipmentStatus(101, "Reserved", 4);
        assertEquals(2, responses.size());
        assertEquals(row(101, "Ambulance", "Reserved", 4, 420), latest().get(0));
        assertTrue(errors.isEmpty());
    }

    /**
     * Description: another client's update reaches this one without any request (live sync).
     * Input: loadPool(), then a push that makes item 105 Available at station 4.
     * Expected: row 105 changes, rows 101 to 104 stay, the order stays, and nothing more is sent.
     */
    @Test
    void pushFromAnotherClientUpdatesTheRow() {
        controller.loadPool();
        List<?> before = latest();
        server.pushAvailable(105, 4);
        assertEquals(before.subList(0, 4), latest().subList(0, 4));
        assertEquals(row(105, "Generator", "Available", 4, 630), latest().get(4));
        assertEquals(1, server.requests().size());
    }

    /**
     * Description: a push that overtakes the first load reply is not overwritten by older data.
     * Input: a push of item 105 at version 2 (Available at station 4), then loadPool() answered
     *        with the older version 1 (105 still Reserved at station 2).
     * Expected: 5 rows, and row 105 shows Available at station 4.
     */
    @Test
    void aPushBeforeTheFirstLoadReplyIsKept() {
        controller.handleResponse(MessageEnvelope.push(MessageType.RESOURCE_UPDATED, new Equipment(105,
                EquipmentType.GENERATOR, ResourceStatus.AVAILABLE, new Station(4), 630, FakeServerClient.SEEDED, 2)));
        controller.loadPool();
        assertEquals(5, latest().size());
        assertEquals(row(105, "Generator", "Available", 4, 630), latest().get(4));
    }

    /**
     * Description: pushes can arrive out of order; an older version never replaces a newer row.
     * Input: loadPool(), a push of 102 at version 2 (Available at station 4), then a late push of
     *        102 at version 1 (OutOfService at station 2).
     * Expected: row 102 still shows Available at station 4.
     */
    @Test
    void anOlderPushDoesNotReplaceANewerRow() {
        controller.loadPool();
        server.pushAvailable(102, 4);
        controller.handleResponse(MessageEnvelope.push(MessageType.RESOURCE_UPDATED, new Equipment(102,
                EquipmentType.FIRE_TRUCK, ResourceStatus.OUT_OF_SERVICE, new Station(2), 890,
                FakeServerClient.SEEDED, 1)));
        assertEquals(row(102, "FireTruck", "Available", 4, 890), latest().get(1));
    }

    /**
     * Description: when the server refuses an update, its reason is shown and the table stays.
     * Input: loadPool(), the server set to answer "No equipment 101", then an update of item 101.
     * Expected: that error, and no second response.
     */
    @Test
    void refusedUpdateShowsTheServersReason() {
        controller.loadPool();
        server.refuse("No equipment 101");
        controller.updateEquipmentStatus(101, "Reserved", 4);
        assertEquals(List.of("No equipment 101"), errors);
        assertEquals(1, responses.size());
        assertTrue(successes.isEmpty());
        assertTrue(conflicts.isEmpty());
    }

    /**
     * Description: a saved update is confirmed with a success message (Task2 B.3).
     * Input: loadPool(), then updateEquipmentStatus(101, "Reserved", 4).
     * Expected: the one message "Equipment 101 updated: Reserved at station 4.", and no error.
     */
    @Test
    void savedUpdateIsConfirmed() {
        controller.loadPool();
        controller.updateEquipmentStatus(101, "Reserved", 4);
        assertEquals(List.of("Equipment 101 updated: Reserved at station 4."), successes);
        assertTrue(errors.isEmpty());
    }

    /**
     * Description: a reservation lost to another client is a conflict, not an ordinary error (Task2 B.4).
     * Input: loadPool(), another client reserves 101 for station 2, then updateEquipmentStatus(101, "Reserved", 3).
     * Expected: the server's reason as a conflict, and no success message or error.
     */
    @Test
    void lostReservationIsAConflict() {
        controller.loadPool();
        server.reservedElsewhere(101, 2);
        controller.updateEquipmentStatus(101, "Reserved", 3);
        assertEquals(List.of("Equipment 101 was changed by another client before your update."), conflicts);
        assertTrue(successes.isEmpty());
        assertTrue(errors.isEmpty());
    }

    /**
     * Description: a lost connection during an update is an error, never a success.
     * Input: loadPool(), the connection set offline, then updateEquipmentStatus(101, "Reserved", 4).
     * Expected: the error "Cannot reach the server." and no success message.
     */
    @Test
    void lostConnectionDuringUpdateIsNotASuccess() {
        controller.loadPool();
        server.goOffline();
        controller.updateEquipmentStatus(101, "Reserved", 4);
        assertEquals(List.of("Cannot reach the server."), errors);
        assertTrue(successes.isEmpty());
    }

    /**
     * Description: a request that cannot reach the server is reported, not lost.
     * Input: the connection set offline, then loadPool().
     * Expected: the error "Cannot reach the server." and no response.
     */
    @Test
    void lostConnectionShowsAnError() {
        server.goOffline();
        controller.loadPool();
        assertEquals(List.of("Cannot reach the server."), errors);
        assertTrue(responses.isEmpty());
    }

    /**
     * Description: a dead connection is reported without the user doing anything.
     * Input: loadPool(), then the connection drops.
     * Expected: the error "Disconnected: Connection closed" and no new request.
     */
    @Test
    void droppedConnectionIsReportedAtOnce() {
        controller.loadPool();
        server.dropConnection();
        assertEquals(List.of("Disconnected: Connection closed"), errors);
        assertEquals(1, server.requests().size());
    }

    /**
     * Description: the controller offers the screen the assignment's three statuses as text.
     * Input: statusChoices().
     * Expected: Available, Reserved, OutOfService; the crew-only Unavailable is not offered.
     */
    @Test
    void statusChoicesAreTheThreeEquipmentStatuses() {
        assertEquals(List.of("Available", "Reserved", "OutOfService"), controller.statusChoices());
    }

    /**
     * Description: every offered choice can be saved and shows up unchanged in the table.
     * Input: updateEquipmentStatus(101, choice, 1) for each of statusChoices().
     * Expected: after each call row 101 shows that choice.
     */
    @Test
    void everyChoiceCanBeSaved() {
        controller.loadPool();
        for (String choice : controller.statusChoices()) {
            controller.updateEquipmentStatus(101, choice, 1);
            assertEquals(row(101, "Ambulance", choice, 1, 420), latest().get(0));
        }
    }

    /**
     * Description: enum names are shown in the spelling the assignment and database use.
     * Input: label() of OUT_OF_SERVICE, AVAILABLE, FIRE_TRUCK, DECONTAMINATION_TENT.
     * Expected: "OutOfService", "Available", "FireTruck", "DecontaminationTent".
     */
    @Test
    void labelUsesTheAssignmentSpelling() {
        assertEquals("OutOfService", ResourcePoolClientController.label(ResourceStatus.OUT_OF_SERVICE));
        assertEquals("Available", ResourcePoolClientController.label(ResourceStatus.AVAILABLE));
        assertEquals("FireTruck", ResourcePoolClientController.label(EquipmentType.FIRE_TRUCK));
        assertEquals("DecontaminationTent", ResourcePoolClientController.label(EquipmentType.DECONTAMINATION_TENT));
    }
}
