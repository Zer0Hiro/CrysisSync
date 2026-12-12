package client.control;

import common.entity.resource.Equipment;
import common.entity.resource.EquipmentType;
import common.entity.resource.ResourceStatus;
import common.entity.resource.Station;
import ocsfplus.protocol.MessageEnvelope;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Controller of the resource pool screen (class_ecb). Until the server calls exist (CS-69)
 * the pool is kept in memory, starting with the 5 rows of sql/crisissync_proto.sql.
 * It reports the pool as one text per item, the columns joined by COLUMN_SEPARATOR:
 * id, type, status, station, engine hours, last status update.
 * class_ecb also lists transfer and crew availability, which Task2 does not ask for.
 */
public class ResourcePoolClientController extends ClientController {

    public static final String COLUMN_SEPARATOR = "\t";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final Clock clock;
    private final Map<Integer, Equipment> pool = new LinkedHashMap<>();

    public ResourcePoolClientController() {
        this(Clock.systemDefaultZone());
    }

    /** Takes the clock so tests can fix the update time. */
    public ResourcePoolClientController(Clock clock) {
        this.clock = clock;
        put(101, EquipmentType.AMBULANCE, ResourceStatus.AVAILABLE, new Station(1), 420);
        put(102, EquipmentType.FIRE_TRUCK, ResourceStatus.AVAILABLE, new Station(1), 890);
        put(103, EquipmentType.BULLDOZER, ResourceStatus.OUT_OF_SERVICE, new Station(2), 1540);
        put(104, EquipmentType.DECONTAMINATION_TENT, ResourceStatus.AVAILABLE, new Station(3), 110);
        put(105, EquipmentType.GENERATOR, ResourceStatus.RESERVED, new Station(2), 630);
    }

    public void loadPool() {
        notifyResponse(rows());
    }

    /** The statuses a user may choose (Task2 B.3), spelled as in the table. */
    public List<String> statusChoices() {
        return Stream.of(ResourceStatus.AVAILABLE, ResourceStatus.RESERVED, ResourceStatus.OUT_OF_SERVICE)
                .map(ResourcePoolClientController::label)
                .toList();
    }

    /**
     * One save for status and station (Task2 B.3). The status is one of statusChoices(), as text,
     * so the screen never touches the entity enum. The screen only sends valid values.
     */
    public void updateEquipmentStatus(int equipmentId, String status, int stationId) {
        Equipment item = pool.get(equipmentId);
        put(equipmentId, item.getType(), statusOf(status), new Station(stationId), item.getEngineHours());
        loadPool();
    }

    @Override
    public void handleResponse(MessageEnvelope response) {
        // No server replies yet: CS-69 handles LOAD_RESOURCES and RESOURCE_UPDATED here.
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

    private void put(int id, EquipmentType type, ResourceStatus status, Station station, int engineHours) {
        pool.put(id, new Equipment(id, type, status, station, engineHours, LocalDateTime.now(clock)));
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
