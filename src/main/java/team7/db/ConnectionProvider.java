package team7.db;

import java.sql.Connection;
import java.sql.SQLException;

// Anything that can hand out a JDBC connection.
@FunctionalInterface
public interface ConnectionProvider {

    Connection getConnection() throws SQLException;
}
