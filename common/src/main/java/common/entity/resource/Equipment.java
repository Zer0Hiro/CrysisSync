package common.entity.resource;

import java.time.LocalDateTime;

/**
 * A piece of equipment: one row of the Equipment table.
 * There is no version field. CS-20 adds row locks in ResourceDAO for concurrency.
 */
public class Equipment extends Resource {
    private static final long serialVersionUID = 1L;

    private final EquipmentType type;
    private final int engineHours;
    private final LocalDateTime lastStatusUpdate;

    public Equipment(int resourceId, EquipmentType type, ResourceStatus status, Station station,
                     int engineHours, LocalDateTime lastStatusUpdate) {
        super(resourceId, status, station);
        this.type = type;
        this.engineHours = engineHours;
        this.lastStatusUpdate = lastStatusUpdate;
    }

    public void markOutOfService() {
        setStatus(ResourceStatus.OUT_OF_SERVICE);
    }

    public void transferTo(Station station) {
        setStation(station);
    }

    public EquipmentType getType() {
        return type;
    }

    public int getEngineHours() {
        return engineHours;
    }

    public LocalDateTime getLastStatusUpdate() {
        return lastStatusUpdate;
    }
}
