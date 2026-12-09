package client.control;

/**
 * Checks the station number typed in the equipment update form.
 * Pure Java (no JavaFX), so it can be unit tested on its own.
 */
public final class EquipmentInput {

    private EquipmentInput() {
    }

    /** True when the text is a whole number of 1 or more (the database rejects 0 and below). */
    public static boolean isValidStation(String station) {
        if (station == null || station.isBlank()) {
            return false;
        }
        try {
            return Integer.parseInt(station.strip()) >= 1;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** The station as a number. Call only after isValidStation returned true. */
    public static int parseStation(String station) {
        return Integer.parseInt(station.strip());
    }
}
