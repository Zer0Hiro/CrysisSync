package server.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Opens JDBC connections to MySQL. Only the server holds the credentials;
 * they are passed in when the server starts, not written in the code.
 */
public class DBConnector {
    private final String url;
    private final String user;
    private final String password;

    /** @param url for example jdbc:mysql://localhost:3306/crisissync_proto */
    public DBConnector(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /** A new connection. The caller closes it (try-with-resources). */
    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }
}
