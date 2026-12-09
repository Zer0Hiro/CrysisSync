package client.control;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * In-memory stand-in for the server, only for demonstration. Starts with the 5 rows of
 * sql/crisissync_proto.sql. Follows the same rules as the database: a valid status,
 * a station of 1 or more, and the version goes up by one on every update.
 */
public class FakeEquipmentService implements EquipmentService {

    private final Clock clock;
    private final List<EquipmentRow> rows = new ArrayList<>();

    public FakeEquipmentService() {
        this(Clock.systemDefaultZone());
    }

    /** Takes the clock so tests can fix the update time. */
    public FakeEquipmentService(Clock clock) {
        this.clock = clock;
        LocalDateTime now = LocalDateTime.now(clock);
        rows.add(new EquipmentRow(101, "Ambulance", "Available", 1, 420, now, 1));
        rows.add(new EquipmentRow(102, "FireTruck", "Available", 1, 890, now, 1));
        rows.add(new EquipmentRow(103, "Bulldozer", "OutOfService", 2, 1540, now, 1));
        rows.add(new EquipmentRow(104, "DecontaminationTent", "Available", 3, 110, now, 1));
        rows.add(new EquipmentRow(105, "Dima Likes Linux", "True", 2, 630, now, 1));
    }

    @Override
    public List<EquipmentRow> loadAll() {
        return List.copyOf(rows);
    }

    @Override
    public EquipmentRow update(int equipmentId, String status, int stationId) {
        if (!EquipmentRow.STATUSES.contains(status)) {
            throw new IllegalArgumentException("Unknown status: " + status);
        }
        if (stationId < 1) {
            throw new IllegalArgumentException("Station must be 1 or more: " + stationId);
        }
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).id() == equipmentId) {
                EquipmentRow updated = rows.get(i).withUpdate(status, stationId, LocalDateTime.now(clock));
                rows.set(i, updated);
                return updated;
            }
        }
        throw new IllegalArgumentException("Unknown equipment: " + equipmentId);
    }
}
