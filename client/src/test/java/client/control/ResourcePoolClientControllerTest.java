package client.control;

import common.entity.resource.EquipmentType;
import common.entity.resource.ResourceStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourcePoolClientControllerTest {

    private static final String SEEDED = "2026-12-09 10:00";

    private ResourcePoolClientController controller;
    private final List<List<?>> responses = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();

    @BeforeEach
    void createController() {
        controller = new ResourcePoolClientController(
                Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC));
        controller.addListener(new ClientListener() {
            @Override
            public void onServerResponse(Object response) {
                responses.add((List<?>) response);
            }

            @Override
            public void showError(String message) {
                errors.add(message);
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
     * Description: loading the pool reports the 5 rows of sql/crisissync_proto.sql.
     * Input: loadPool() with a clock fixed at 2026-12-09 10:00.
     * Expected: one response with rows 101 to 105, in the assignment's spelling, tab separated.
     */
    @Test
    void loadPoolReportsTheFiveSeedRows() {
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
     * Description: updating a status changes only that item's status and reports the pool again.
     * Input: updateEquipmentStatus(101, RESERVED).
     * Expected: row 101 shows Reserved with station 1 unchanged, and no error.
     */
    @Test
    void updateEquipmentStatusChangesTheStatus() {
        controller.updateEquipmentStatus(101, ResourceStatus.RESERVED);
        assertEquals(row(101, "Ambulance", "Reserved", 1, 420), latest().get(0));
        assertTrue(errors.isEmpty());
    }

    /**
     * Description: transferring changes only that item's station and reports the pool again.
     * Input: transferEquipment(103, 7).
     * Expected: row 103 shows station 7 with status OutOfService unchanged, and no error.
     */
    @Test
    void transferEquipmentChangesTheStation() {
        controller.transferEquipment(103, 7);
        assertEquals(row(103, "Bulldozer", "OutOfService", 7, 1540), latest().get(2));
        assertTrue(errors.isEmpty());
    }

    /**
     * Description: a change to one item leaves the other items as they were, in the same order.
     * Input: loadPool(), then transferEquipment(102, 9).
     * Expected: rows 101 and 103-105 are identical before and after.
     */
    @Test
    void changesDoNotTouchOtherItems() {
        controller.loadPool();
        List<?> before = latest();
        controller.transferEquipment(102, 9);
        assertEquals(before.get(0), latest().get(0));
        assertEquals(before.subList(2, 5), latest().subList(2, 5));
    }

    /**
     * Description: changing an item that does not exist is reported as an error.
     * Input: updateEquipmentStatus(999, RESERVED) and transferEquipment(999, 2).
     * Expected: two errors that name id 999, and no pool response.
     */
    @Test
    void unknownEquipmentIsReported() {
        controller.updateEquipmentStatus(999, ResourceStatus.RESERVED);
        controller.transferEquipment(999, 2);
        assertEquals(List.of("No equipment with id 999", "No equipment with id 999"), errors);
        assertTrue(responses.isEmpty());
    }

    /**
     * Description: equipment cannot be UNAVAILABLE (that status is for crew) or have no status.
     * Input: updateEquipmentStatus(101, UNAVAILABLE) and updateEquipmentStatus(101, null).
     * Expected: two errors and no pool response.
     */
    @Test
    void unavailableOrMissingStatusIsRejected() {
        controller.updateEquipmentStatus(101, ResourceStatus.UNAVAILABLE);
        controller.updateEquipmentStatus(101, null);
        assertEquals(2, errors.size());
        assertTrue(responses.isEmpty());
    }

    /**
     * Description: a station below 1 is rejected, like the CHECK in the database.
     * Input: transferEquipment(101, 0) and transferEquipment(101, -3).
     * Expected: two errors and no pool response.
     */
    @Test
    void stationBelowOneIsRejected() {
        controller.transferEquipment(101, 0);
        controller.transferEquipment(101, -3);
        assertEquals(2, errors.size());
        assertTrue(responses.isEmpty());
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
