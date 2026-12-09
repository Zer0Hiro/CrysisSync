package client.control;

import java.util.Optional;

/**
 * Checks the host and port typed on the connection screen.
 * Pure Java (no JavaFX), so it can be unit tested on its own.
 */
public final class ConnectionInput {

    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65535;

    private ConnectionInput() {
    }

    /** Returns an error message, or empty when the host is acceptable. */
    public static Optional<String> hostError(String host) {
        if (host == null || host.isBlank()) {
            return Optional.of("Enter the server host or IP address.");
        }
        if (host.strip().chars().anyMatch(Character::isWhitespace)) {
            return Optional.of("The host cannot contain spaces.");
        }
        return Optional.empty();
    }

    /** Returns an error message, or empty when the port is a whole number from 1 to 65535. */
    public static Optional<String> portError(String port) {
        String message = "Port must be a whole number from " + MIN_PORT + " to " + MAX_PORT + ".";
        if (port == null || port.isBlank()) {
            return Optional.of("Enter the server port.");
        }
        try {
            int value = Integer.parseInt(port.strip());
            return value >= MIN_PORT && value <= MAX_PORT ? Optional.empty() : Optional.of(message);
        } catch (NumberFormatException e) {
            return Optional.of(message);
        }
    }

    /** First problem found in host then port, or empty when both are fine. */
    public static Optional<String> firstError(String host, String port) {
        return hostError(host).or(() -> portError(port));
    }

    /** The port as a number. Call only after portError returned empty. */
    public static int parsePort(String port) {
        return Integer.parseInt(port.strip());
    }
}
