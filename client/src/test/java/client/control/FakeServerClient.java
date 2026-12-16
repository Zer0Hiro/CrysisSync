package client.control;

import common.entity.resource.Equipment;
import common.entity.resource.EquipmentType;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;
import common.protocol.MessageType;
import ocsfplus.protocol.MessageEnvelope;

import java.io.IOException;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Test double: a connection that answers like CrisisSyncServer, without a network or database.
 * It holds the 5 rows of sql/crisissync_proto.sql and answers on the calling thread.
 */
public class FakeServerClient extends CrisisSyncClient {

    public static final LocalDateTime SEEDED = LocalDateTime.of(2026, 12, 9, 10, 0);

    /** One request the controller sent. */
    public record Request(String action, Serializable payload) {
    }

    private final List<Request> requests = new ArrayList<>();
    private final Map<Integer, Equipment> stored = new LinkedHashMap<>();
    private final Map<String, Consumer<MessageEnvelope>> pushListeners = new LinkedHashMap<>();
    private String refusal;
    private boolean offline;

    public FakeServerClient() {
        super("localhost", 0);
        store(101, EquipmentType.AMBULANCE, ResourceStatus.AVAILABLE, 1, 420);
        store(102, EquipmentType.FIRE_TRUCK, ResourceStatus.AVAILABLE, 1, 890);
        store(103, EquipmentType.BULLDOZER, ResourceStatus.OUT_OF_SERVICE, 2, 1540);
        store(104, EquipmentType.DECONTAMINATION_TENT, ResourceStatus.AVAILABLE, 3, 110);
        store(105, EquipmentType.GENERATOR, ResourceStatus.RESERVED, 2, 630);
    }

    public List<Request> requests() {
        return requests;
    }

    /** From now on every request is answered with this error, and nothing changes. */
    public void refuse(String reason) {
        refusal = reason;
    }

    /** From now on every request fails, as on a lost connection. */
    public void goOffline() {
        offline = true;
    }

    /** As if the server went away: runs what CrisisSyncClient runs on a dead connection. */
    public void dropConnection() {
        offline = true;
        connectionClosed();
    }

    /** As if another client made this item Available at the given station. */
    public void pushAvailable(int id, int station) {
        Equipment old = stored.get(id);
        push(store(id, old.getType(), ResourceStatus.AVAILABLE, station, old.getEngineHours()));
    }

    /**
     * As if another client reserved this item and its push has not arrived yet.
     * The returned Runnable delivers the push.
     */
    public Runnable reservedElsewhere(int id, int station) {
        Equipment old = stored.get(id);
        Equipment reserved = store(id, old.getType(), ResourceStatus.RESERVED, station, old.getEngineHours());
        return () -> push(reserved);
    }

    @Override
    public CompletableFuture<MessageEnvelope> sendRequest(Enum<?> action, Serializable payload) {
        requests.add(new Request(action.name(), payload));
        if (offline) {
            return CompletableFuture.failedFuture(new IOException("Connection lost"));
        }
        MessageEnvelope request = MessageEnvelope.request(action, payload);
        if (refusal != null) {
            return CompletableFuture.completedFuture(MessageEnvelope.error(request, refusal));
        }
        if (request.isAction(MessageType.LOAD_RESOURCES)) {
            boolean availableOnly = Boolean.TRUE.equals(payload);
            return CompletableFuture.completedFuture(MessageEnvelope.ok(request, new ArrayList<>(
                    stored.values().stream().filter(e -> !availableOnly || e.isAvailable()).toList())));
        }
        Equipment edited = (Equipment) payload;
        Equipment held = stored.get(edited.getResourceId());
        // The server's rules: an update based on an old version is a conflict, and an
        // OutOfService item cannot be reserved.
        if (held.getVersion() != edited.getVersion()) {
            return CompletableFuture.completedFuture(MessageEnvelope.conflict(request, "Equipment "
                    + edited.getResourceId() + " was changed by another client before your update."));
        }
        if (edited.getStatus() == ResourceStatus.RESERVED && held.getStatus() == ResourceStatus.OUT_OF_SERVICE) {
            return CompletableFuture.completedFuture(MessageEnvelope.badRequest(request, "Equipment "
                    + edited.getResourceId() + " is out of service and cannot be reserved."));
        }
        push(store(edited.getResourceId(), edited.getType(), edited.getStatus(),
                edited.getStation().getStationId(), edited.getEngineHours()));
        return CompletableFuture.completedFuture(MessageEnvelope.ok(request, null));
    }

    @Override
    public void onPush(Enum<?> action, Consumer<MessageEnvelope> listener) {
        pushListeners.put(action.name(), listener);
    }

    private Equipment store(int id, EquipmentType type, ResourceStatus status, int station, int hours) {
        Equipment old = stored.get(id);
        int version = old == null ? 1 : old.getVersion() + 1;
        Equipment item = new Equipment(id, type, status, new Station(station), hours, SEEDED, version);
        stored.put(id, item);
        return item;
    }

    private void push(Equipment item) {
        Consumer<MessageEnvelope> listener = pushListeners.get(MessageType.RESOURCE_UPDATED.name());
        if (listener != null) {
            listener.accept(MessageEnvelope.push(MessageType.RESOURCE_UPDATED, item));
        }
    }
}
