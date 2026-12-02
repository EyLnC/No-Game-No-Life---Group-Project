package team7.db;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

//Opens connections to the MariaDB database
public final class DatabaseConnector implements ConnectionProvider {

    private static final String CONFIG_FILE = "/application-local.properties";

    private final String url;
    private final String user;
    private final String password;

    // null when the settings file could not be read
    private final String configError;

    private DatabaseConnector() {
        Properties props = new Properties();
        String error = null;

        try (InputStream in = DatabaseConnector.class.getResourceAsStream(CONFIG_FILE)) {
            if (in == null) {
                error = CONFIG_FILE + " not found on the classpath";
            } else {
                props.load(in);
            }
        } catch (IOException e) {
            error = "could not read " + CONFIG_FILE + ": " + e.getMessage();
        }

        this.url = props.getProperty("db.url");
        this.user = props.getProperty("db.user");
        this.password = props.getProperty("db.password");
        this.configError = error;
    }

    private static final class Holder {
        private static final DatabaseConnector INSTANCE = new DatabaseConnector();
    }

    public static DatabaseConnector getInstance() {
        return Holder.INSTANCE;
    }

    @Override
    public Connection getConnection() throws SQLException {
        if (configError != null) {
            throw new SQLException("Database settings could not be read: " + configError);
        }
        if (url == null) {
            throw new SQLException("db.url is missing in " + CONFIG_FILE);
        }
        return DriverManager.getConnection(url, user, password);
    }
}
