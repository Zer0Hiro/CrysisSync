package server.testutil;

import common.entity.resource.Equipment;
import common.entity.resource.EquipmentType;
import common.entity.resource.Resource;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;
import server.dao.ResourceDAO;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * In-memory ResourceDAO for tests: no MySQL. Injected into the controllers in
 * place of the real DAO. Holds a list of equipment, applies updates to it,
 * records the update calls, and can be told to fail with an SQLException.
 * Its methods are synchronized, like MySQL running UPDATEs on one row one after the other,
 * because OCSF runs each client on its own thread.
 */
public class FakeResourceDAO extends ResourceDAO {

    /** One updateStatus call. */
    public record UpdateCall(int resourceId, ResourceStatus status, int stationId) {
    }

    private final List<Resource> items = new ArrayList<>();
    public final List<UpdateCall> updates = new ArrayList<>();
    public SQLException failWith;

    public FakeResourceDAO() {
        super(null); // never opens a connection
    }

    /** The five items of the Task 2 table (101-105), as sql/crisissync_proto.sql inserts them. */
    public static FakeResourceDAO withTask2Equipment() {
        FakeResourceDAO dao = new FakeResourceDAO();
        dao.add(101, EquipmentType.AMBULANCE, ResourceStatus.AVAILABLE, 1);
        dao.add(102, EquipmentType.FIRE_TRUCK, ResourceStatus.AVAILABLE, 1);
        dao.add(103, EquipmentType.BULLDOZER, ResourceStatus.OUT_OF_SERVICE, 2);
        dao.add(104, EquipmentType.DECONTAMINATION_TENT, ResourceStatus.AVAILABLE, 3);
        dao.add(105, EquipmentType.GENERATOR, ResourceStatus.RESERVED, 2);
        return dao;
    }

    public void add(int id, EquipmentType type, ResourceStatus status, int stationId) {
        items.add(equipment(id, type, status, stationId, 1));
    }

    @Override
    public synchronized List<Resource> findAll() throws SQLException {
        if (failWith != null) {
            throw failWith;
        }
        return new ArrayList<>(items);
    }

    @Override
    public synchronized UpdateResult updateStatus(int resourceId, ResourceStatus status, int stationId,
                                                  int seenVersion) throws SQLException {
        if (failWith != null) {
            throw failWith;
        }
        updates.add(new UpdateCall(resourceId, status, stationId));
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) instanceof Equipment e && e.getResourceId() == resourceId) {
                // Same rules as ResourceDAO: the version must still match.
                if (e.getVersion() != seenVersion) {
                    return UpdateResult.CONFLICT;
                }
                if (status == ResourceStatus.RESERVED && e.getStatus() != ResourceStatus.AVAILABLE) {
                    return UpdateResult.REFUSED;
                }
                items.set(i, equipment(resourceId, e.getType(), status, stationId, e.getVersion() + 1));
                return UpdateResult.UPDATED;
            }
        }
        return UpdateResult.NOT_FOUND;
    }

    private static Equipment equipment(int id, EquipmentType type, ResourceStatus status, int stationId,
                                       int version) {
        return new Equipment(id, type, status, new Station(stationId), 100, LocalDateTime.of(2026, 1, 1, 8, 0),
                version);
    }
}
