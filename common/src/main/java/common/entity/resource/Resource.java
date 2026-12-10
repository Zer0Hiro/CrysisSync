package common.entity.resource;

import java.io.Serializable;

/**
 * A resource that can be reserved for a task: equipment or a crew member.
 */
public abstract class Resource implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int resourceId;
    private ResourceStatus status;
    private Station station;

    protected Resource(int resourceId, ResourceStatus status, Station station) {
        this.resourceId = resourceId;
        this.status = status;
        this.station = station;
    }

    public boolean isAvailable() {
        return status == ResourceStatus.AVAILABLE;
    }

    /** @throws IllegalStateException if the resource is not available */
    public void reserve() {
        if (!isAvailable()) {
            throw new IllegalStateException("Resource " + resourceId + " is " + status);
        }
        status = ResourceStatus.RESERVED;
    }

    public void release() {
        if (status == ResourceStatus.RESERVED) {
            status = ResourceStatus.AVAILABLE;
        }
    }

    public int getResourceId() {
        return resourceId;
    }

    public ResourceStatus getStatus() {
        return status;
    }

    protected void setStatus(ResourceStatus status) {
        this.status = status;
    }

    public Station getStation() {
        return station;
    }

    protected void setStation(Station station) {
        this.station = station;
    }
}
