package server.dao;

import common.entity.resource.Equipment;
import common.entity.resource.EquipmentType;
import common.entity.resource.Resource;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and updates resources in MySQL. Prototype scope: the Equipment table of
 * crisissync_proto. Every query is a PreparedStatement with ? placeholders, so a
 * value is never pasted into the SQL text (no SQL injection).
 */
public class ResourceDAO {

    /**
     * Result of updateStatus. CONFLICT: the row changed after the client read it (another client
     * updated it first). REFUSED: only an Available item can be reserved.
     */
    public enum UpdateResult { UPDATED, NOT_FOUND, CONFLICT, REFUSED }

    private static final String SELECT_ALL_SQL =
            "SELECT equipment_id, equipment_type, status, current_station_id, "
            + "engine_hours, last_status_update, version "
            + "FROM Equipment ORDER BY equipment_id";

    /**
     * Optimistic locking (Task2 B.4, option A): the UPDATE only changes the row if its version is
     * still the one the client read. The server sets the time, not the client, and adds 1 to the
     * version, so every other client holding the old version now loses.
     */
    private static final String UPDATE_STATUS_SQL =
            "UPDATE Equipment "
            + "SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 "
            + "WHERE equipment_id = ? AND version = ?";

    /** Reads the row without locking it. */
    private static final String READ_SQL =
            "SELECT status, version FROM Equipment WHERE equipment_id = ?";

    private final DBConnector connector;

    public ResourceDAO(DBConnector connector) {
        this.connector = connector;
    }

    /** All equipment, ordered by id. */
    public List<Resource> findAll() throws SQLException {
        try (Connection conn = connector.openConnection();
             PreparedStatement ps = conn.prepareStatement(SELECT_ALL_SQL);
             ResultSet rs = ps.executeQuery()) {
            List<Resource> resources = new ArrayList<>();
            while (rs.next()) {
                resources.add(new Equipment(
                        rs.getInt("equipment_id"),
                        typeFromDb(rs.getString("equipment_type")),
                        statusFromDb(rs.getString("status")),
                        new Station(rs.getInt("current_station_id")),
                        rs.getInt("engine_hours"),
                        rs.getTimestamp("last_status_update").toLocalDateTime(),
                        rs.getInt("version")));
            }
            return resources;
        }
    }

    /**
     * Sets the status and station of one item, with optimistic locking: nothing is locked, and
     * the UPDATE succeeds only if the row's version is still seenVersion. When several clients
     * update the same item at the same moment, MySQL runs their UPDATEs one after the other;
     * the first one changes the version, so the others match no row and get CONFLICT.
     *
     * @param seenVersion the row version the client's update is based on
     * @return CONFLICT if another client changed the row since this client read it,
     *         REFUSED if the item is to be reserved but is not Available
     */
    public UpdateResult updateStatus(int resourceId, ResourceStatus status, int stationId, int seenVersion)
            throws SQLException {
        try (Connection conn = connector.openConnection()) {
            ResourceStatus current;
            int version;
            try (PreparedStatement read = conn.prepareStatement(READ_SQL)) {
                read.setInt(1, resourceId);
                try (ResultSet rs = read.executeQuery()) {
                    if (!rs.next()) {
                        return UpdateResult.NOT_FOUND;
                    }
                    current = statusFromDb(rs.getString("status"));
                    version = rs.getInt("version");
                }
            }
            // Another client already saved a change this client has not seen.
            if (version != seenVersion) {
                return UpdateResult.CONFLICT;
            }
            // Only an Available item can be reserved: not one that is already Reserved,
            // and not a faulty (OutOfService) one.
            if (status == ResourceStatus.RESERVED && current != ResourceStatus.AVAILABLE) {
                return UpdateResult.REFUSED;
            }
            try (PreparedStatement ps = conn.prepareStatement(UPDATE_STATUS_SQL)) {
                ps.setString(1, statusToDb(status));
                ps.setInt(2, stationId);
                ps.setInt(3, resourceId);
                ps.setInt(4, seenVersion);
                // 0 rows: another client's UPDATE changed the version first (race condition).
                return ps.executeUpdate() == 1 ? UpdateResult.UPDATED : UpdateResult.CONFLICT;
            }
        }
    }

    // The table stores the assignment's spelling (OutOfService, FireTruck);
    // the enums use Java constant names.

    private static ResourceStatus statusFromDb(String value) {
        return switch (value) {
            case "Available" -> ResourceStatus.AVAILABLE;
            case "Reserved" -> ResourceStatus.RESERVED;
            case "OutOfService" -> ResourceStatus.OUT_OF_SERVICE;
            default -> throw new IllegalArgumentException("Unknown status in DB: " + value);
        };
    }

    private static String statusToDb(ResourceStatus status) {
        return switch (status) {
            case AVAILABLE -> "Available";
            case RESERVED -> "Reserved";
            case OUT_OF_SERVICE -> "OutOfService";
            case UNAVAILABLE -> throw new IllegalArgumentException("Equipment cannot be UNAVAILABLE");
        };
    }

    private static EquipmentType typeFromDb(String value) {
        return switch (value) {
            case "Ambulance" -> EquipmentType.AMBULANCE;
            case "FireTruck" -> EquipmentType.FIRE_TRUCK;
            case "Bulldozer" -> EquipmentType.BULLDOZER;
            case "DecontaminationTent" -> EquipmentType.DECONTAMINATION_TENT;
            case "Generator" -> EquipmentType.GENERATOR;
            default -> throw new IllegalArgumentException("Unknown equipment type in DB: " + value);
        };
    }
}
