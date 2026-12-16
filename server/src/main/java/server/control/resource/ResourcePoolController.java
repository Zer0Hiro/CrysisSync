package server.control.resource;

import common.entity.resource.Resource;
import common.entity.resource.ResourceStatus;
import server.control.support.AuditLogController;
import server.control.support.LogType;
import server.control.support.NotificationController;
import server.dao.ResourceDAO;
import server.dao.ResourceDAO.UpdateResult;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Reads and updates the resource pool through ResourceDAO, records every query
 * and update in the audit log, and pushes changes to the clients.
 * Gets all its collaborators in the constructor (set up by ServerApp), so it
 * creates nothing itself and can be tested with fakes.
 */
public class ResourcePoolController {

    private final ResourceDAO resourceDAO;
    private final AuditLogController auditLog;
    private final NotificationController notifications;

    public ResourcePoolController(ResourceDAO resourceDAO, AuditLogController auditLog,
                                  NotificationController notifications) {
        this.resourceDAO = Objects.requireNonNull(resourceDAO, "resourceDAO");
        this.auditLog = Objects.requireNonNull(auditLog, "auditLog");
        this.notifications = Objects.requireNonNull(notifications, "notifications");
    }

    /**
     * The resources of the pool.
     *
     * @param availableOnly true to keep only AVAILABLE resources
     */
    public List<Resource> findResources(boolean availableOnly) throws SQLException {
        List<Resource> all = resourceDAO.findAll();
        List<Resource> result = availableOnly
                ? all.stream().filter(Resource::isAvailable).toList()
                : all;
        auditLog.log(LogType.SELECT, "SELECT Equipment -> " + result.size() + " rows"
                + (availableOnly ? " (available only)" : ""));
        return result;
    }

    /**
     * Sets the status and station of one item (the Task 2 update form), then
     * pushes the updated item to all clients. The audit log shows which client
     * won the race and which was blocked (Task2 B.4).
     *
     * @param seenVersion the row version the client's update is based on
     * @param clientName  who sent the update, for the audit log
     * @return NOT_FOUND, CONFLICT or REFUSED if nothing was changed or sent
     */
    public UpdateResult updateEquipment(int equipmentId, ResourceStatus status, int stationId,
                                        int seenVersion, String clientName) throws SQLException {
        UpdateResult result = resourceDAO.updateStatus(equipmentId, status, stationId, seenVersion);
        if (result == UpdateResult.NOT_FOUND) {
            auditLog.log(LogType.INFO, "UPDATE Equipment " + equipmentId + ": no such item");
            return result;
        }
        if (result == UpdateResult.CONFLICT) {
            auditLog.log(LogType.BLOCKED, equipmentId + ": " + clientName
                    + " blocked, another client changed it first (version changed) -> conflict, not saved");
            return result;
        }
        if (result == UpdateResult.REFUSED) {
            auditLog.log(LogType.INFO, equipmentId + ": " + clientName
                    + " refused, only an Available item can be reserved");
            return result;
        }
        auditLog.log(LogType.WON, equipmentId + ": " + clientName + " won, its version matched (UPDATE ... WHERE version = ?)");
        auditLog.log(LogType.UPDATE, "UPDATE Equipment " + equipmentId + ": status=" + status
                + ", station=" + stationId + " -> committed");

        Resource updated = findById(equipmentId);
        if (updated != null) {
            notifications.broadcastResourceUpdate(updated);
            auditLog.log(LogType.BROADCAST, "Equipment " + equipmentId + " sent to all clients");
        }
        return result;
    }

    /** Re-reads the item, so the push carries what the database now holds. */
    private Resource findById(int resourceId) throws SQLException {
        for (Resource resource : resourceDAO.findAll()) {
            if (resource.getResourceId() == resourceId) {
                return resource;
            }
        }
        return null;
    }
}
