package server.dao;

import common.entity.resource.ResourceStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import server.dao.ResourceDAO.UpdateResult;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * ResourceDAO's row lock against a real MySQL (Task2 B.4). Needs the crisissync_proto
 * schema (sql/crisissync_proto.sql) and server/db.properties; skipped without them.
 * Uses item 101 and puts it back to Available at station 1 afterwards.
 */
class ResourceDAOLockingTest {

    private static final int ITEM = 101;

    private DBConnector connector;
    private ResourceDAO dao;

    @BeforeEach
    void connect() throws IOException, SQLException {
        Path file = findDbProperties();
        assumeTrue(file != null, "No db.properties: MySQL tests skipped");
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(file)) {
            props.load(reader);
        }
        connector = new DBConnector(props.getProperty("db.url"), props.getProperty("db.user"),
                props.getProperty("db.password"));
        dao = new ResourceDAO(connector);
        reset();
    }

    @AfterEach
    void restore() throws SQLException {
        if (connector != null) {
            reset();
        }
    }

    /**
     * Description: three clients reserve item 101 at the same moment (the defense scenario).
     * Expected: exactly one UPDATED, two CONFLICT, and the row holds the winner's station.
     */
    @Test
    void onlyOneOfThreeSimultaneousReservationsWins() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<UpdateResult>> results = new ArrayList<>();
        int seen = Integer.parseInt(read("version"));
        for (int station = 2; station <= 4; station++) {
            int target = station;
            results.add(pool.submit(() -> {
                start.await();
                return dao.updateStatus(ITEM, ResourceStatus.RESERVED, target, seen);
            }));
        }
        start.countDown();

        List<UpdateResult> outcomes = new ArrayList<>();
        int winnerStation = 0;
        for (int i = 0; i < results.size(); i++) {
            UpdateResult outcome = results.get(i).get(10, TimeUnit.SECONDS);
            outcomes.add(outcome);
            if (outcome == UpdateResult.UPDATED) {
                winnerStation = i + 2;
            }
        }
        pool.shutdown();

        assertEquals(1, outcomes.stream().filter(r -> r == UpdateResult.UPDATED).count(), outcomes.toString());
        assertEquals(2, outcomes.stream().filter(r -> r == UpdateResult.CONFLICT).count(), outcomes.toString());
        assertEquals("Reserved", read("status"));
        assertEquals(String.valueOf(winnerStation), read("current_station_id"));
    }

    /**
     * Description: while another transaction holds the row lock, updateStatus waits, then
     * sees the status that transaction committed.
     * Expected: the update is still waiting after 1 second; after the other commit it
     * returns CONFLICT and the row keeps the other transaction's station.
     */
    @Test
    void secondRequestWaitsForTheLockThenSeesTheCommittedStatus() throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        int seen = Integer.parseInt(read("version"));
        try (Connection holder = connector.openConnection()) {
            holder.setAutoCommit(false);
            try (PreparedStatement lock = holder.prepareStatement(
                    "SELECT status FROM Equipment WHERE equipment_id = ? FOR UPDATE")) {
                lock.setInt(1, ITEM);
                lock.executeQuery().close();
            }

            Future<UpdateResult> waiting = pool.submit(() -> dao.updateStatus(ITEM, ResourceStatus.RESERVED, 3, seen));
            Thread.sleep(1000);
            assertFalse(waiting.isDone(), "updateStatus did not wait for the row lock");

            try (PreparedStatement reserve = holder.prepareStatement(
                    "UPDATE Equipment SET status = 'Reserved', current_station_id = 2, version = version + 1 "
                    + "WHERE equipment_id = ?")) {
                reserve.setInt(1, ITEM);
                reserve.executeUpdate();
            }
            holder.commit();

            assertEquals(UpdateResult.CONFLICT, waiting.get(10, TimeUnit.SECONDS));
        } finally {
            pool.shutdown();
        }
        assertEquals("2", read("current_station_id"));
    }

    /** db.properties in the working directory, or in server/ when run from the project root. */
    private static Path findDbProperties() {
        for (Path candidate : List.of(Path.of("db.properties"), Path.of("server", "db.properties"))) {
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private void reset() throws SQLException {
        try (Connection conn = connector.openConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE Equipment SET status = 'Available', current_station_id = 1 WHERE equipment_id = ?")) {
            ps.setInt(1, ITEM);
            assertTrue(ps.executeUpdate() == 1, "Item " + ITEM + " is missing: run sql/crisissync_proto.sql");
        }
    }

    private String read(String column) throws SQLException {
        try (Connection conn = connector.openConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT " + column + " FROM Equipment WHERE equipment_id = ?")) {
            ps.setInt(1, ITEM);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        }
    }
}
