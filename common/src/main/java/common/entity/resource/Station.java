package common.entity.resource;

import java.io.Serializable;

/**
 * A station where resources are located.
 */
public class Station implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int stationId;
    private final String name;
    private final double latitude;
    private final double longitude;

    public Station(int stationId, String name, double latitude, double longitude) {
        this.stationId = stationId;
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /** A station known only by its id. The prototype Equipment table stores nothing else. */
    public Station(int stationId) {
        this(stationId, null, 0, 0);
    }

    public int getStationId() {
        return stationId;
    }

    public String getName() {
        return name;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }
}
