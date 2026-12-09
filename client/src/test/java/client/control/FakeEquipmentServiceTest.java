package client.control;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FakeEquipmentServiceTest {

    private static final Instant START = Instant.parse("2026-12-09T10:00:00Z");

    private FakeEquipmentService service;

    @BeforeEach
    void createService() {
        service = new FakeEquipmentService(Clock.fixed(START, ZoneOffset.UTC));
    }

    private EquipmentRow row(int id) {
        return service.loadAll().stream().filter(r -> r.id() == id).findFirst().orElseThrow();
    }

    /**
     * Description: the fake data starts with the same 5 rows as sql/crisissync_proto.sql.
     * Input: loadAll() on a new service.
     * Expected: ids 101-105 with types Ambulance, FireTruck, Bulldozer, DecontaminationTent, Generator,
     *           statuses Available, Available, OutOfService, Available, Reserved, and version 1 everywhere.
     */
    @Test
    void startsWithTheFiveSeedRows() {
        List<EquipmentRow> rows = service.loadAll();
        assertEquals(List.of(101, 102, 103, 104, 105), rows.stream().map(EquipmentRow::id).toList());
        assertEquals(List.of("Ambulance", "FireTruck", "Bulldozer", "DecontaminationTent", "Generator"),
                rows.stream().map(EquipmentRow::type).toList());
        assertEquals(List.of("Available", "Available", "OutOfService", "Available", "Reserved"),
                rows.stream().map(EquipmentRow::status).toList());
        assertEquals(List.of(1, 1, 2, 3, 2), rows.stream().map(EquipmentRow::stationId).toList());
        assertEquals(List.of(420, 890, 1540, 110, 630), rows.stream().map(EquipmentRow::engineHours).toList());
        assertEquals(List.of(1, 1, 1, 1, 1), rows.stream().map(EquipmentRow::version).toList());
    }

    /**
     * Description: the list returned by loadAll cannot be used to change the service's data.
     * Input: loadAll(), then try to remove a row from the returned list.
     * Expected: an UnsupportedOperationException, and a second loadAll() still has 5 rows.
     */
    @Test
    void loadAllReturnsAListThatCannotBeChanged() {
        List<EquipmentRow> rows = service.loadAll();
        assertThrows(UnsupportedOperationException.class, () -> rows.remove(0));
        assertEquals(5, service.loadAll().size());
    }

    /**
     * Description: update sets the new status and station on the item.
     * Input: update(101, "Reserved", 7).
     * Expected: the returned row and the row in loadAll() both have status "Reserved" and station 7.
     */
    @Test
    void updateChangesStatusAndStation() {
        EquipmentRow returned = service.update(101, "Reserved", 7);
        assertEquals("Reserved", returned.status());
        assertEquals(7, returned.stationId());
        assertEquals(returned, row(101));
    }

    /**
     * Description: every update raises the version by one, like the database version column.
     * Input: update(101, "Reserved", 1), then update(101, "Available", 1).
     * Expected: version 2 after the first update, 3 after the second.
     */
    @Test
    void updateRaisesTheVersionByOneEachTime() {
        assertEquals(2, service.update(101, "Reserved", 1).version());
        assertEquals(3, service.update(101, "Available", 1).version());
    }

    /**
     * Description: an update stamps the row with the current time.
     * Input: a service whose clock is fixed at 2026-12-09 10:00, update(102, "Reserved", 1).
     * Expected: lastStatusUpdate is 2026-12-09T10:00.
     */
    @Test
    void updateSetsTheLastStatusUpdateTime() {
        assertEquals(LocalDateTime.of(2026, 12, 9, 10, 0), service.update(102, "Reserved", 1).lastStatusUpdate());
    }

    /**
     * Description: an update changes only status, station, time and version, not the other fields.
     * Input: update(103, "Available", 9).
     * Expected: id 103, type "Bulldozer" and engine hours 1540 stay the same.
     */
    @Test
    void updateKeepsIdTypeAndEngineHours() {
        EquipmentRow updated = service.update(103, "Available", 9);
        assertEquals(103, updated.id());
        assertEquals("Bulldozer", updated.type());
        assertEquals(1540, updated.engineHours());
    }

    /**
     * Description: an update to one item does not change the other items.
     * Input: update(101, "Reserved", 7).
     * Expected: rows 102-105 are the same as before the update.
     */
    @Test
    void updateDoesNotTouchOtherRows() {
        List<EquipmentRow> before = service.loadAll();
        service.update(101, "Reserved", 7);
        List<EquipmentRow> after = service.loadAll();
        assertEquals(before.subList(1, 5), after.subList(1, 5));
    }

    /**
     * Description: the three statuses of the database are all accepted.
     * Input: update(104, status, 1) for "Available", "Reserved" and "OutOfService".
     * Expected: no exception, and each returned row has the requested status.
     */
    @Test
    void everyAllowedStatusIsAccepted() {
        for (String status : EquipmentRow.STATUSES) {
            assertEquals(status, service.update(104, status, 1).status());
        }
    }

    /**
     * Description: an item that does not exist cannot be updated.
     * Input: update(999, "Reserved", 1).
     * Expected: an IllegalArgumentException, and no row changed.
     */
    @Test
    void unknownEquipmentIsRejected() {
        List<EquipmentRow> before = service.loadAll();
        assertThrows(IllegalArgumentException.class, () -> service.update(999, "Reserved", 1));
        assertEquals(before, service.loadAll());
    }

    /**
     * Description: a status the database does not allow is rejected.
     * Input: update(101, "Broken", 1) and update(101, "OUT_OF_SERVICE", 1).
     * Expected: an IllegalArgumentException each time, and row 101 unchanged.
     */
    @Test
    void unknownStatusIsRejected() {
        EquipmentRow before = row(101);
        assertThrows(IllegalArgumentException.class, () -> service.update(101, "Broken", 1));
        assertThrows(IllegalArgumentException.class, () -> service.update(101, "OUT_OF_SERVICE", 1));
        assertEquals(before, row(101));
    }

    /**
     * Description: a station below 1 is rejected, like the CHECK in the database.
     * Input: update(101, "Available", 0) and update(101, "Available", -3).
     * Expected: an IllegalArgumentException each time, and row 101 unchanged.
     */
    @Test
    void stationBelowOneIsRejected() {
        EquipmentRow before = row(101);
        assertThrows(IllegalArgumentException.class, () -> service.update(101, "Available", 0));
        assertThrows(IllegalArgumentException.class, () -> service.update(101, "Available", -3));
        assertEquals(before, row(101));
    }
}
