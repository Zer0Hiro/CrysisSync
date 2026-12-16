package common.entity.resource;

import java.time.LocalDateTime;

/**
 * A piece of equipment: one row of the Equipment table.
 * version is the row's version column: the server adds 1 on every update. A client sends the
 * version it last saw with an update, so the server can refuse an update based on an old row,
 * and a client keeps a pushed row only if it is not older than the one it holds.
 */
public class Equipment extends Resource {
    private static final long serialVersionUID = 1L;

    private final EquipmentType type;
    private final int engineHours;
    private final LocalDateTime lastStatusUpdate;
    private final int version;

    /** A row at version 1, the table's default. */
    public Equipment(int resourceId, EquipmentType type, ResourceStatus status, Station station,
                     int engineHours, LocalDateTime lastStatusUpdate) {
        this(resourceId, type, status, station, engineHours, lastStatusUpdate, 1);
    }

    public Equipment(int resourceId, EquipmentType type, ResourceStatus status, Station station,
                     int engineHours, LocalDateTime lastStatusUpdate, int version) {
        super(resourceId, status, station);
        this.type = type;
        this.engineHours = engineHours;
        this.lastStatusUpdate = lastStatusUpdate;
        this.version = version;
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

    public int getVersion() {
        return version;
    }
}
