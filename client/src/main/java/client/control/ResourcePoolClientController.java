package client.control;

import common.entity.resource.Equipment;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;
import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;
import ocsfplus.protocol.ResponseStatus;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Stream;

/**
 * Controller of the resource pool screen (class_ecb). Loads the pool from the server, sends
 * updates, and follows the RESOURCE_UPDATED pushes, so every client shows the same rows.
 * It reports the pool as one text per item, the columns joined by COLUMN_SEPARATOR:
 * id, type, status, station, engine hours, last status update.
 * class_ecb also lists transfer and crew availability, which Task2 does not ask for.
 */
public class ResourcePoolClientController extends ClientController {

    public static final String COLUMN_SEPARATOR = "\t";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    /** The equipment as the server last sent it, by id. Replies arrive on the network thread. */
    private final Map<Integer, Equipment> pool = new ConcurrentSkipListMap<>();

    public ResourcePoolClientController(CrisisSyncClient client) {
        super(client);
        subscribe(MessageType.RESOURCE_UPDATED);
    }

    /** Loads the whole pool (Task2 READ step). */
    public void loadPool() {
        // false: the whole pool, not only the available items.
        sendRequest(MessageType.LOAD_RESOURCES, Boolean.FALSE);
    }

    /** The statuses a user may choose (Task2 B.3), spelled as in the table. */
    public List<String> statusChoices() {
        return Stream.of(ResourceStatus.AVAILABLE, ResourceStatus.RESERVED, ResourceStatus.OUT_OF_SERVICE)
                .map(ResourcePoolClientController::label)
                .toList();
    }

    /**
     * One save for status and station (Task2 B.3). The status is one of statusChoices(), as text,
     * so the screen never touches the entity enum. The server sets the update time, and the table
     * changes when its push arrives. A saved update is confirmed with a success message.
     * The update carries the row version this client holds, so the server refuses it if another
     * client changed the item in the meantime.
     *
     * @return completes when the server has answered (or the request failed), so the screen
     *         can block a second Update until then
     */
    public CompletableFuture<Void> updateEquipmentStatus(int equipmentId, String status, int stationId) {
        Equipment current = pool.get(equipmentId);
        if (current == null) {
            notifyError("Equipment " + equipmentId + " is not loaded.");
            return CompletableFuture.completedFuture(null);
        }
        return sendRequest(MessageType.UPDATE_EQUIPMENT_STATUS, new Equipment(equipmentId, current.getType(),
                statusOf(status), new Station(stationId), current.getEngineHours(),
                current.getLastStatusUpdate(), current.getVersion()))
                .handle((reply, failure) -> {
                    if (failure == null && reply.isOk()) {
                        notifySuccess("Equipment " + equipmentId + " updated: " + status
                                + " at station " + stationId + ".");
                    }
                    return null;
                });
    }

    @Override
    public void handleResponse(MessageEnvelope response) {
        if (response.getStatus() == ResponseStatus.CONFLICT) {
            // Another client changed the item first (Task2 B.4); its push brings the winning row.
            notifyConflict(response.getErrorMessage());
        } else if (!response.isOk()) {
            notifyError(response.getErrorMessage());
        } else if (response.isAction(MessageType.LOAD_RESOURCES)) {
            // The server answers clients in parallel, so a push can overtake this reply:
            // for each item the higher version wins.
            ((List<?>) response.getPayload()).forEach(item -> store((Equipment) item));
            notifyResponse(rows());
        } else if (response.isAction(MessageType.RESOURCE_UPDATED)) {
            store((Equipment) response.getPayload());
            notifyResponse(rows());
        }
        // A successful update needs nothing here: the RESOURCE_UPDATED push carries the new row.
    }

    /** The assignment's spelling of an enum value: OUT_OF_SERVICE becomes OutOfService. */
    static String label(Enum<?> value) {
        StringBuilder label = new StringBuilder();
        for (String word : value.name().split("_")) {
            label.append(word.charAt(0)).append(word.substring(1).toLowerCase(Locale.ROOT));
        }
        return label.toString();
    }

    private static ResourceStatus statusOf(String choice) {
        return Stream.of(ResourceStatus.values())
                .filter(status -> label(status).equals(choice))
                .findFirst()
                .orElseThrow();
    }

    /** Keeps the item unless this client already holds a newer version of it. */
    private void store(Equipment item) {
        pool.merge(item.getResourceId(), item,
                (held, received) -> received.getVersion() >= held.getVersion() ? received : held);
    }

    private List<String> rows() {
        return pool.values().stream()
                .map(item -> String.join(COLUMN_SEPARATOR,
                        String.valueOf(item.getResourceId()),
                        label(item.getType()),
                        label(item.getStatus()),
                        String.valueOf(item.getStation().getStationId()),
                        String.valueOf(item.getEngineHours()),
                        TIME.format(item.getLastStatusUpdate())))
                .toList();
    }
}
