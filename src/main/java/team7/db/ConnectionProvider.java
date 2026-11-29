package team7.db;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Anything that can hand out a JDBC connection.
 *
 * DIP: GameDao depends on this interface, not on DatabaseConnector,
 * so a test (or a different database) can supply its own connections.
 */
@FunctionalInterface
public interface ConnectionProvider {

    Connection getConnection() throws SQLException;
}
