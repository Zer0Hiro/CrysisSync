package client.control;

import java.time.LocalDateTime;
import java.util.List;

/**
 * One line of the Equipment table: the 7 columns of the Equipment table in the database.
 * Temporary client-side copy; to be replaced by the shared Equipment class once the
 * server protocol (CS-21) defines one in common.
 */
public record EquipmentRow(int id, String type, String status, int stationId, int engineHours,
                           LocalDateTime lastStatusUpdate, int version) {

    /** The status values the database accepts. */
    public static final List<String> STATUSES = List.of("Available", "Reserved", "OutOfService");

    /** Copy with a new status and station, a new update time, and the version one higher. */
    public EquipmentRow withUpdate(String newStatus, int newStationId, LocalDateTime updatedAt) {
        return new EquipmentRow(id, type, newStatus, newStationId, engineHours, updatedAt, version + 1);
    }
}
