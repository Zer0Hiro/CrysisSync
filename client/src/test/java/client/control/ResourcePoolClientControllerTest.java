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
     * Description: one update saves the new status and the new station together.
     * Input: updateEquipmentStatus(101, "Reserved", 4).
     * Expected: one response where row 101 shows Reserved at station 4, and no error.
     */
    @Test
    void updateSavesStatusAndStationTogether() {
        controller.updateEquipmentStatus(101, "Reserved", 4);
        assertEquals(1, responses.size());
        assertEquals(row(101, "Ambulance", "Reserved", 4, 420), latest().get(0));
        assertTrue(errors.isEmpty());
    }

    /**
     * Description: an update to one item leaves the other items as they were, in the same order.
     * Input: loadPool(), then updateEquipmentStatus(102, "Reserved", 9).
     * Expected: rows 101 and 103-105 are identical before and after.
     */
    @Test
    void updateDoesNotTouchOtherItems() {
        controller.loadPool();
        List<?> before = latest();
        controller.updateEquipmentStatus(102, "Reserved", 9);
        assertEquals(before.get(0), latest().get(0));
        assertEquals(before.subList(2, 5), latest().subList(2, 5));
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
