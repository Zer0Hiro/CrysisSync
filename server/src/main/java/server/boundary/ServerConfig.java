package server.boundary;

import java.util.Properties;

/**
 * Server settings from db.properties (next to the jar, not in git):
 * db.url, db.user, db.password and optional server.port (default 5555).
 * See server/db.properties.example.
 */
public record ServerConfig(String dbUrl, String dbUser, String dbPassword, int port) {

    /** File name, looked up in the working directory. */
    public static final String FILE_NAME = "db.properties";

    public static final int DEFAULT_PORT = 5555;

    /**
     * @throws IllegalArgumentException if a db key is missing or the port is not a number in 1-65535
     */
    public static ServerConfig from(Properties props) {
        String url = required(props, "db.url");
        String user = required(props, "db.user");
        // An empty password is allowed (local MySQL without one), a missing key is not.
        String password = props.getProperty("db.password");
        if (password == null) {
            throw new IllegalArgumentException("Missing db.password in " + FILE_NAME);
        }
        return new ServerConfig(url, user, password, port(props.getProperty("server.port")));
    }

    private static String required(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing " + key + " in " + FILE_NAME);
        }
        return value.trim();
    }

    private static int port(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULT_PORT;
        }
        try {
            int port = Integer.parseInt(value.trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("server.port must be a number from 1 to 65535, was: " + value);
        }
    }

    /** Hides the password, so the config can be logged. */
    @Override
    public String toString() {
        return "ServerConfig[dbUrl=" + dbUrl + ", dbUser=" + dbUser + ", port=" + port + "]";
    }
}
