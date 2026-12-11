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

    private static final String SELECT_ALL_SQL =
            "SELECT equipment_id, equipment_type, status, current_station_id, "
            + "engine_hours, last_status_update "
            + "FROM Equipment ORDER BY equipment_id";

    /** The server sets the time, not the client. version is kept because the table requires it. */
    private static final String UPDATE_STATUS_SQL =
            "UPDATE Equipment "
            + "SET status = ?, current_station_id = ?, last_status_update = NOW(), version = version + 1 "
            + "WHERE equipment_id = ?";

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
                        rs.getTimestamp("last_status_update").toLocalDateTime()));
            }
            return resources;
        }
    }

    /**
     * Sets the status and station of one item.
     *
     * @return false if there is no item with this id
     */
    public boolean updateStatus(int resourceId, ResourceStatus status, int stationId) throws SQLException {
        try (Connection conn = connector.openConnection();
             PreparedStatement ps = conn.prepareStatement(UPDATE_STATUS_SQL)) {
            ps.setString(1, statusToDb(status));
            ps.setInt(2, stationId);
            ps.setInt(3, resourceId);
            return ps.executeUpdate() == 1;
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
