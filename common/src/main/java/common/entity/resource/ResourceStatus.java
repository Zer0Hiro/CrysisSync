package common.entity.resource;

/**
 * Status of a resource. UNAVAILABLE is for crew members only (vacation, sickness);
 * the prototype Equipment table uses the other three.
 */
public enum ResourceStatus {
    AVAILABLE,
    RESERVED,
    UNAVAILABLE,
    OUT_OF_SERVICE
}
