package client.control;

import java.util.List;

/**
 * Where the equipment screen gets its rows and sends its changes.
 * FakeEquipmentService is used for now; the real server calls replace it later.
 */
public interface EquipmentService {

    /** All equipment rows. */
    List<EquipmentRow> loadAll();

    /**
     * Sets the status and station of one item.
     *
     * @return the row as it is after the change
     * @throws IllegalArgumentException if the item, status or station is not valid
     */
    EquipmentRow update(int equipmentId, String status, int stationId);
}
