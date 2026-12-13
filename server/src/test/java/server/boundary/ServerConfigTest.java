package server.boundary;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerConfigTest {

    private static Properties props(String... keyValues) {
        Properties p = new Properties();
        for (int i = 0; i < keyValues.length; i += 2) {
            p.setProperty(keyValues[i], keyValues[i + 1]);
        }
        return p;
    }

    @Test
    void readsAllSettings() {
        ServerConfig config = ServerConfig.from(props(
                "db.url", "jdbc:mysql://localhost:3306/crisissync_proto",
                "db.user", "root", "db.password", "secret", "server.port", "6000"));

        assertEquals("jdbc:mysql://localhost:3306/crisissync_proto", config.dbUrl());
        assertEquals("root", config.dbUser());
        assertEquals("secret", config.dbPassword());
        assertEquals(6000, config.port());
    }

    @Test
    void portDefaultsTo5555AndEmptyPasswordIsAllowed() {
        ServerConfig config = ServerConfig.from(props("db.url", "jdbc:x", "db.user", "root", "db.password", ""));

        assertEquals(ServerConfig.DEFAULT_PORT, config.port());
        assertEquals("", config.dbPassword());
    }

    @Test
    void missingKeysAreReportedByName() {
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ServerConfig.from(props("db.user", "root", "db.password", "x")))
                .getMessage().contains("db.url"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ServerConfig.from(props("db.url", "jdbc:x", "db.password", "x")))
                .getMessage().contains("db.user"));
        assertTrue(assertThrows(IllegalArgumentException.class,
                () -> ServerConfig.from(props("db.url", "jdbc:x", "db.user", "root")))
                .getMessage().contains("db.password"));
    }

    @Test
    void badPortIsRejected() {
        for (String port : new String[] {"abc", "0", "70000"}) {
            assertThrows(IllegalArgumentException.class, () -> ServerConfig.from(props(
                    "db.url", "jdbc:x", "db.user", "root", "db.password", "", "server.port", port)), port);
        }
    }

    @Test
    void toStringHidesThePassword() {
        ServerConfig config = ServerConfig.from(props("db.url", "jdbc:x", "db.user", "root", "db.password", "secret"));

        assertFalse(config.toString().contains("secret"));
    }
}
