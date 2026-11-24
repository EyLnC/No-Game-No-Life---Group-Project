package team7.db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Opens connections to the MariaDB database.
 *
 * Settings are read from src/main/resources/application-local.properties,
 * which is NOT committed. Copy application-local.properties.example and
 * fill in your own password.
 */
public final class DatabaseConnector {

    private static final String CONFIG_FILE = "/application-local.properties";

    private static String url;
    private static String user;
    private static String password;
    private static boolean loaded;

    private DatabaseConnector() {
    }

    private static synchronized void load() throws IOException {
        if (loaded) {
            return;
        }
        Properties props = new Properties();
        try (InputStream in = DatabaseConnector.class.getResourceAsStream(CONFIG_FILE)) {
            if (in == null) {
                throw new IOException(CONFIG_FILE + " not found on the classpath");
            }
            props.load(in);
        }
        url = props.getProperty("db.url");
        user = props.getProperty("db.user");
        password = props.getProperty("db.password");
        loaded = true;
    }

    public static Connection getConnection() throws SQLException {
        try {
            load();
        } catch (IOException e) {
            throw new SQLException("Database settings could not be read", e);
        }
        return DriverManager.getConnection(url, user, password);
    }
}
